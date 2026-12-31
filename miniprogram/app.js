/**
 * 小短弓全局状态。
 *
 * 登录模型（v1.2 游客浏览版，与后端契约一致）：
 * - **启动不静默登录**：游客可自由浏览学校、商品、求购广场
 * - token 7 天有效，无 refresh；401 + code 1002 时静默走 wx.login 重登录
 * - 游客选的学校存本地（mk_school），不带服务端身份；登录后沿用并走 A05 重签 token
 * - 写操作（联系卖家/发布/收藏/发求购）由 requireLogin 拦截跳登录页，登录后自动继续原操作
 */
const config = require('./utils/config')

/** 学校缓存键：`{ id, name }` 是唯一被承认的形状 */
const SCHOOL_KEY = 'mk_school'
/** 公共配置缓存键（用于冷启动同步读取单校模式开关与默认校，避免闪烁） */
const PUBLIC_CONFIG_KEY = 'mk_public_config'

/**
 * 学校对象归一化：**id 与 name 必须同时有效**才认，否则返回 null。
 *
 * 为什么必须有这道闸：`{ id: 3, name: undefined }` 这种半截对象落盘后是 truthy，
 * 首页 `if (!school)` 会判成「已选校」→ 顶部永远显示占位「选择学校」且不再回落到
 * 选校页，用户重新选校也无从修好。所有写入与恢复都必须先过归一化。
 */
function normalizeSchool(raw) {
  if (!raw || typeof raw !== 'object') return null
  const id = raw.id
  if (id === undefined || id === null || id === '') return null
  const name = typeof raw.name === 'string' ? raw.name.trim() : ''
  if (!name) return null
  return { id, name }
}

App({
  onLaunch(options = {}) {
    const query = options.query || {}
    if (config.IS_LOCAL_SIMULATOR && query.demo === '1') {
      this.globalData.demoMode = true
      this.globalData.remoteMode = false
      this.globalData.token = query.guest === '1' ? '' : 'xiaoduangong-demo-1'
      this.globalData.school = { id: 1, name: '北京大学' }
      return
    }
    this.globalData.demoMode = false
    this.globalData.remoteMode = !!(config.IS_LOCAL_SIMULATOR && query.remote === '1')
    // 模拟器在本地网关与线上服务器之间切换时，清掉上一环境的鉴权与学校缓存，避免签名不匹配 401
    if (config.IS_LOCAL_SIMULATOR) {
      const simEnv = this.globalData.remoteMode ? 'remote' : 'local'
      const prevEnv = wx.getStorageSync('mk_sim_env')
      if (prevEnv && prevEnv !== simEnv) {
        ['mk_token', 'mk_logged_explicit', 'mk_phone_checked', PUBLIC_CONFIG_KEY, SCHOOL_KEY].forEach(k => {
          try { wx.removeStorageSync(k) } catch (e) { /* 清缓存失败不影响启动 */ }
        })
      }
      try { wx.setStorageSync('mk_sim_env', simEnv) } catch (e) { /* 落盘失败不影响启动 */ }
    }
    // 静默把本地存的 token / 学校带上；token 有效性由第一个请求验证
    this.globalData.token = wx.getStorageSync('mk_token') || ''
    // 读取本地公共配置缓存（仅同步读取，不发网络请求）
    const cachedCfg = wx.getStorageSync(PUBLIC_CONFIG_KEY)
    if (cachedCfg && typeof cachedCfg === 'object') {
      this.globalData.publicConfig = cachedCfg
    }
    // 学校缓存先校验再认：脏缓存（历史半截对象）直接清掉、视为「未选校」，
    // 交给首页引导重选——这是脏状态的唯一自愈入口
    let cached = normalizeSchool(wx.getStorageSync(SCHOOL_KEY))
    if (!cached) {
      try { wx.removeStorageSync(SCHOOL_KEY) } catch (e) { /* 清缓存失败不影响启动 */ }
    }
    // 若缓存已明确为单校模式，游客态直接同步收敛到默认学校，冷启动零闪烁
    const cfg = this.globalData.publicConfig
    const defaultSchool = cfg && cfg.multiSchoolEnabled === false ? normalizeSchool(cfg.defaultSchool) : null
    if (!this.globalData.token && defaultSchool && (!cached || String(cached.id) !== String(defaultSchool.id))) {
      cached = defaultSchool
      try { wx.setStorageSync(SCHOOL_KEY, defaultSchool) } catch (e) { /* 落盘失败不影响本次会话 */ }
    }
    this.globalData.school = cached
  },

  globalData: {
    demoMode: false,
    remoteMode: false,
    token: '',
    school: null, // { id, name } —— 游客与登录态共用；游客=纯本地，登录=token 签发
    publicConfig: null, // GET /configs/public 缓存
    userInfo: null,
    __afterLogin: null // 登录成功后待执行的动作（requireLogin 拦截时暂存）
  },

  isMultiSchoolEnabled() {
    if (this.globalData.demoMode) return true
    if (this.globalData.publicConfig && typeof this.globalData.publicConfig.multiSchoolEnabled === 'boolean') {
      return this.globalData.publicConfig.multiSchoolEnabled
    }
    return false
  },

  getDefaultSchool() {
    const cfg = this.globalData.publicConfig
    return normalizeSchool(cfg && cfg.defaultSchool)
  },

  apiOrigin() {
    if (config.IS_LOCAL_SIMULATOR && this.globalData.demoMode) return config.DEMO_ORIGIN
    if (config.IS_LOCAL_SIMULATOR && this.globalData.remoteMode) return config.REMOTE_ORIGIN
    return config.IMG_BASE
  },

  /**
   * 同步公共配置并按需执行单校默认对齐（单例去重，避免循环依赖 utils/request.js）。
   */
  ensurePublicConfig({ force = false } = {}) {
    if (this.globalData.demoMode) {
      return Promise.resolve({ multiSchoolEnabled: true, defaultSchool: null })
    }
    if (!force && this._publicConfigLoaded && this.globalData.publicConfig) {
      return this.alignSingleSchool(this.globalData.publicConfig).then(() => this.globalData.publicConfig)
    }
    if (this._configPromise) return this._configPromise
    this._configPromise = new Promise(resolve => {
      wx.request({
        url: this.apiOrigin() + '/mk/api/configs/public',
        method: 'GET',
        header: { 'Content-Type': 'application/json' },
        success: res => {
          const body = res && res.data
          if (res && res.statusCode === 200 && body && body.code === 0 && body.data) {
            const nextCfg = body.data
            this.globalData.publicConfig = nextCfg
            this._publicConfigLoaded = true
            try { wx.setStorageSync(PUBLIC_CONFIG_KEY, nextCfg) } catch (e) { /* 缓存失败不影响运行 */ }
            this.alignSingleSchool(nextCfg).then(() => resolve(nextCfg))
            return
          }
          resolve(this.globalData.publicConfig || null)
        },
        fail: () => resolve(this.globalData.publicConfig || null)
      })
    }).finally(() => { this._configPromise = null })
    return this._configPromise
  },

  /**
   * 单校默认模式下对齐当前学校（游客直写本地，已登录自动 PUT /user/school 换签 token）。
   */
  alignSingleSchool(cfg) {
    if (!cfg || cfg.multiSchoolEnabled !== false) return Promise.resolve()
    const target = normalizeSchool(cfg.defaultSchool)
    if (!target) return Promise.resolve()
    const cur = this.globalData.school
    if (cur && String(cur.id) === String(target.id) && cur.name === target.name) {
      return Promise.resolve()
    }
    if (!this.globalData.token) {
      this.setSchool(target)
      return Promise.resolve()
    }
    if (this._alignSchoolPromise) return this._alignSchoolPromise
    this._alignSchoolPromise = new Promise(resolve => {
      wx.request({
        url: this.apiOrigin() + '/mk/api/user/school',
        method: 'PUT',
        data: { schoolId: target.id },
        header: {
          'Content-Type': 'application/json',
          Authorization: 'Bearer ' + this.globalData.token
        },
        success: res => {
          const body = res && res.data
          if (res && res.statusCode === 200 && body && body.code === 0 && body.data) {
            const d = body.data
            if (d.token) this.setToken(d.token)
            const s = d.school || target
            const saved = this.setSchool({ id: s.id || target.id, name: s.name || target.name })
            if (this.globalData.userInfo && saved) {
              this.globalData.userInfo = {
                ...this.globalData.userInfo,
                schoolId: saved.id,
                schoolName: saved.name
              }
            }
          }
          resolve()
        },
        fail: () => resolve()
      })
    }).finally(() => { this._alignSchoolPromise = null })
    return this._alignSchoolPromise
  },

  isLogged() {
    return !!this.globalData.token
  },

  setToken(token) {
    this.globalData.token = token
    if (!this.globalData.demoMode) wx.setStorageSync('mk_token', token)
  },

  /**
   * 写入全局 + 本地的当前学校。**带校验**，返回真正生效的学校对象（可能等于旧值）。
   *
   * - id 与 name 都有效：正常写入并落盘
   * - name 为空 / 非对象 / undefined：整次**忽略**，不覆盖已有的完整学校
   * - 显式传 `null`：清空（注销账号等场景），同时删掉本地缓存
   *
   * @param {{id: number|string, name: string}|null} school 待写入的学校
   * @returns {{id: number|string, name: string}|null} 生效后的学校
   */
  setSchool(school) {
    const prev = this.globalData.school || null
    // 只有**显式传 null** 才算清空。`undefined` 必须走「无效写入」分支：
    // 否则任何 setSchool(maybeUndefined) —— 例如某个字段读失败、接口没回 school ——
    // 都会静默把内存与缓存里的学校一起抹掉，等于亲手制造回「选择学校」的脏状态
    if (school === null) {
      this.globalData.school = null
      if (!this.globalData.demoMode) {
        try { wx.removeStorageSync(SCHOOL_KEY) } catch (e) { /* 落盘失败不影响内存态 */ }
      }
      return null
    }
    const next = normalizeSchool(school)
    if (!next) {
      // 半截写入（name 为空 / 非对象 / undefined）：整次忽略，保留已有完整学校
      // （有校名总比「选择学校」好，且首页据此不会把用户弹回选校页）
      return prev
    }
    // 幂等：同一所学校不重复写盘
    if (prev && String(prev.id) === String(next.id) && prev.name === next.name) return prev
    this.globalData.school = next
    if (!this.globalData.demoMode) {
      try { wx.setStorageSync(SCHOOL_KEY, next) } catch (e) { /* 落盘失败不影响本次会话 */ }
    }
    return next
  }
})
