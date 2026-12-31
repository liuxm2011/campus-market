const { doLogin, markLogged, markPhoneBound, clearAuth, api, consumeAfterLogin, isExplicitLogged } = require('../../utils/request')
const app = getApp()

Page({
  data: {
    redirect: '/pages/home/index',
    hasCallback: false,
    logging: false,
    demoMode: false,
    mode: '',
    // 仅在发布拦截跳入（?mode=phone）时显示手机号绑定卡片
    needPhone: false,
    schoolName: '',
    multiSchoolEnabled: false,
    // 隐私合规整改：协议需用户自主勾选同意，默认不勾选（不得默认同意）
    agreed: false
  },

  onLoad(options = {}) {
    const mode = options.mode || ''
    const needPhone = mode === 'phone'
    const defaultSchool = typeof app.getDefaultSchool === 'function' ? app.getDefaultSchool() : null
    const schoolName = (app.globalData.school && app.globalData.school.name) || (defaultSchool && defaultSchool.name) || ''
    const multiSchoolEnabled = typeof app.isMultiSchoolEnabled === 'function' ? app.isMultiSchoolEnabled() : false
    this.setData({
      redirect: options.redirect ? decodeURIComponent(options.redirect) : '/pages/home/index',
      hasCallback: options.cb === '1',
      demoMode: app.globalData.demoMode === true,
      mode,
      needPhone,
      agreed: needPhone && isExplicitLogged(),
      schoolName,
      multiSchoolEnabled
    })
    if (typeof app.ensurePublicConfig === 'function' && !app.globalData.demoMode) {
      app.ensurePublicConfig().then(cfg => {
        if (!cfg) return
        const s = app.globalData.school || cfg.defaultSchool
        this.setData({
          multiSchoolEnabled: !!cfg.multiSchoolEnabled,
          schoolName: (s && s.name) || this.data.schoolName
        })
      }).catch(() => {})
    }
  },

  onShow() {
    // 不再自动把已登录用户切入第二步绑手机号，保持 1 次点击直通体验
  },

  /** 协议勾选状态（checkbox-group bindchange：勾选数组非空 = 已同意） */
  onAgreeChange(e) {
    this.setData({ agreed: (e.detail.value || []).length > 0 })
  },

  /** 微信一键登录（新老用户均 1 次点击完成；手机号绑定延后到发布提交时） */
  async onLogin() {
    if (this.data.logging) return
    if (!this.data.demoMode && !this.data.agreed) {
      const ok = await new Promise(resolve => {
        wx.showModal({
          title: '服务协议与隐私保护',
          content: '登录前请阅读并同意《用户协议》与《隐私政策》。',
          cancelText: '不同意',
          confirmText: '同意并登录',
          success: res => resolve(!!res.confirm),
          fail: () => resolve(false)
        })
      })
      if (!ok) return
      this.setData({ agreed: true })
    }
    this.setData({ logging: true })
    try {
      await doLogin()
      markLogged()
      if (app.globalData.userInfo && app.globalData.userInfo.hasPhone) {
        markPhoneBound()
      }
      // 后端单校模式登录已直接签发带学校 token，此时零额外请求；多校模式保留游客选校同步
      await this.ensureTokenSchool()
      wx.showToast({ title: '登录成功', icon: 'success' })
      this.goBack()
    } catch (e) {
      wx.showToast({ title: e.message || '登录失败，请重试', icon: 'none' })
      this.setData({ logging: false })
    }
  },

  /**
   * 自愈：登录返回的 userInfo.schoolId 为空 = token 无学校。
   * 用本地缓存学校补 A05（换校重签）；多校模式下无缓存则回首页引导选校。
   */
  async ensureTokenSchool() {
    const u = app.globalData.userInfo
    if (u && u.schoolId) return
    const guest = app.globalData.school
    if (guest && guest.id) {
      await this.syncGuestSchool()
    }
  },

  onNeedAgree() {
    wx.showToast({ title: '请先勾选同意用户协议与隐私政策', icon: 'none' })
  },

  /**
   * 发布前补绑手机号（button open-type=getPhoneNumber，仅 mode=phone 时触发）。
   */
  async onPhone(e) {
    if (!this.data.demoMode && !this.data.agreed) {
      wx.showToast({ title: '请先勾选同意用户协议与隐私政策', icon: 'none' })
      return
    }
    if (!e.detail || !e.detail.code) {
      wx.showToast({ title: '需要手机号授权才能发布内容', icon: 'none' })
      return
    }
    if (this.data.logging) return
    this.setData({ logging: true })
    try {
      await api.post('/user/phone', { code: e.detail.code })
      markLogged()
      markPhoneBound()
      await this.ensureTokenSchool()
      wx.showToast({ title: '手机号已绑定', icon: 'success' })
      setTimeout(() => this.goBack(), 400)
    } catch (err) {
      wx.showToast({ title: err.message || '绑定失败，请重试', icon: 'none' })
    } finally {
      this.setData({ logging: false })
    }
  },

  /**
   * 把游客选的学校同步进账号（A05 换校并重签 token）。
   */
  async syncGuestSchool() {
    const guest = app.globalData.school
    if (!guest || !guest.id) return
    const u = app.globalData.userInfo
    const tokenSchoolId = u && u.schoolId
    if (tokenSchoolId && Number(guest.id) === Number(tokenSchoolId)) return
    try {
      const d = await api.put('/user/school', { schoolId: guest.id })
      if (d && d.token) app.setToken(d.token)
      const s = (d && d.school) || {}
      app.setSchool({ id: s.id || guest.id, name: s.name || guest.name })
    } catch (e) { /* 换校失败不阻断登录，进首页后用户可再切 */ }
  },

  goBack() {
    const pages = getCurrentPages()
    if (pages.length > 1) {
      wx.navigateBack()
    } else {
      wx.reLaunch({ url: this.data.redirect })
    }
  },

  /** 暂不绑定手机号：已显式登录用户保留登录态，只取消待执行发布动作 */
  onSkipPhone() {
    if (!isExplicitLogged()) {
      clearAuth()
    }
    consumeAfterLogin()
    this.setData({ needPhone: false })
    const pages = getCurrentPages()
    if (pages.length > 1) {
      wx.navigateBack()
    } else {
      wx.switchTab({ url: '/pages/home/index' })
    }
  },

  /** 用户不想登录，返回继续浏览（游客态继续有效） */
  onCancel() {
    this.goBack()
  },

  /** 协议可点（合规：用户同意前必须能查看协议全文） */
  goAgreement(e) {
    const tab = (e && e.currentTarget && e.currentTarget.dataset && e.currentTarget.dataset.tab) || 'agreement'
    wx.navigateTo({ url: `/pages/agreement/index?tab=${tab}` })
  }
})
