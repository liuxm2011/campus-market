const { api, requireLogin, consumeAfterLogin, resetPhoneCheck } = require('../../utils/request')
const { isSkillCategory, formatWantedBudget } = require('../../utils/wanted-category')
const app = getApp()

const PHONE_RE = /^1[3-9]\d{9}$/

const SKILL_PRESETS = [
  { label: 'PPT排版', template: '求帮忙做一套课程展示 PPT 排版，大概 15 页，', match: /PPT|排版/i },
  { label: '视频剪辑', template: '求帮忙剪一条 1 分钟左右的校园活动视频，', match: /视频|剪辑/i },
  { label: '约拍修图', template: '想约本校同学拍一组校园写真/修图，', match: /摄影|修图|约拍/i },
  { label: '海报设计', template: '求帮忙设计一张社团活动宣传海报，', match: /海报|设计/i },
  { label: '活动摄影', template: '周末社团活动需要同学帮忙现场跟拍，', match: /摄影|拍摄/i },
  { label: '其他帮忙', template: '想找本校同学帮忙处理一项小任务：', match: /其他|互助|技能/i }
]

const ITEM_PRESETS = [
  { label: '高数/考研教材', template: '想收一本高数/考研教材，笔记干净一点最好，', match: /教材|考研|图书|书/i },
  { label: '显示器/数码', template: '想收一台自用显示器或数码配件，功能正常即可，', match: /数码|电子|电脑/i },
  { label: '校园代步车', template: '想收一辆校园代步自行车/电动车，校内看车，', match: /代步|运动|出行|车/i },
  { label: '宿舍日用', template: '想收一件宿舍实用小物（如台灯/小风扇/收纳），', match: /生活|日用|宿舍/i }
]

function computeContactSummary(phone, wechat, qq, hasPhone) {
  const parts = []
  if ((phone || '').trim()) parts.push('手机')
  if ((wechat || '').trim()) parts.push('微信')
  if ((qq || '').trim()) parts.push('QQ')
  if (parts.length) return `已填 ${parts.join('/')}`
  return hasPhone ? '已绑定手机' : '默认账号资料'
}

Page({
  data: {
    categories: [],
    catIndex: -1,
    skill: false,
    allowKindChoice: false,
    loadingCategories: true,
    categoryError: false,
    skillPresets: SKILL_PRESETS,
    itemPresets: ITEM_PRESETS,
    activePreset: '',
    rawText: '',
    kw: '',
    budgetMin: '',
    budgetMax: '',
    budgetSummary: '预算面议',
    conds: [
      { key: '', label: '不限成色' },
      { key: 'NEW', label: '全新' },
      { key: 'LIKE_NEW', label: '几乎全新' },
      { key: 'LIGHT_USED', label: '轻微使用' }
    ],
    condKey: '',
    expireDays: 15,
    description: '',
    deliveryType: 'MEET',
    phone: '',
    wechat: '',
    qq: '',
    hasPhone: false,
    contactSummary: '默认账号资料',
    showMore: false,
    aiParsing: false,
    aiParsedTip: '',
    aiRiskLevel: '',
    aiRiskReason: '',
    submitting: false
  },

  onLoad(options = {}) {
    this._options = options
    let rawKw = String(options.kw || '')
    try { rawKw = decodeURIComponent(rawKw) } catch (e) {}
    const initKw = rawKw.trim().slice(0, 40)
    this.setData({
      skill: options.kind === 'skill',
      kw: initKw,
      rawText: initKw
    })
    this.loadCategories()
    api.get('/configs/public').then(c => {
      if (c && c.wantedExpireDays) this.setData({ expireDays: c.wantedExpireDays })
    }).catch(() => {})
  },

  async loadCategories() {
    const options = this._options || {}
    this.setData({ loadingCategories: true, categoryError: false })
    try {
      const result = await api.get('/categories')
      const available = result.list || result
      this._availableCategories = available
      const preset = available.find(category => String(category.id) === String(options.categoryId))
      const skill = options.kind === 'skill' || (options.kind !== 'item' && isSkillCategory(preset))
      const categories = available.filter(category => isSkillCategory(category) === skill)
      const matchedIndex = categories.findIndex(category => String(category.id) === String(options.categoryId))
      this.setData({
        skill,
        categories,
        catIndex: matchedIndex < 0 && categories.length === 1 ? 0 : matchedIndex,
        allowKindChoice: options.choose === '1'
      })
    } catch (_) {
      this.setData({ categoryError: true })
    } finally {
      this.setData({ loadingCategories: false })
    }
  },

  onShow() {
    if (app.globalData.token) this.loadContactPrefill()
    const action = consumeAfterLogin()
    if (action === 'submit-wanted') {
      this.submit()
    }
  },

  loadContactPrefill() {
    if (!app.globalData.token) return
    api.get('/user/me').then(d => {
      if (!d) return
      const hasPhone = !!d.hasPhone
      const patch = { hasPhone }
      let nextWechat = this.data.wechat
      let nextQq = this.data.qq
      if (!this.data.phone && !this.data.wechat && !this.data.qq) {
        if (d.wechat) { patch.wechat = d.wechat; nextWechat = d.wechat }
        if (d.qq) { patch.qq = d.qq; nextQq = d.qq }
      }
      patch.contactSummary = computeContactSummary(this.data.phone, nextWechat, nextQq, hasPhone)
      this.setData(patch)
    }).catch(() => {})
  },

  onRawText(e) {
    const val = e.detail.value
    const patch = { rawText: val }
    if (!this._manualKw) patch.kw = val.trim().slice(0, 40)
    this.setData(patch)
  },

  onPickPreset(e) {
    const idx = Number(e.currentTarget.dataset.idx)
    const list = this.data.skill ? this.data.skillPresets : this.data.itemPresets
    const item = list[idx]
    if (!item) return
    const patch = {
      activePreset: item.label,
      rawText: item.template,
      kw: item.template.trim().slice(0, 40),
      aiParsedTip: ''
    }
    this._manualKw = false
    if (item.match && this.data.categories.length) {
      const ci = this.data.categories.findIndex(c => item.match.test(c.name || ''))
      if (ci >= 0) patch.catIndex = ci
    }
    this.setData(patch)
  },

  onKw(e) {
    this._manualKw = true
    this.setData({ kw: e.detail.value })
  },

  onKind(e) {
    const skill = e.currentTarget.dataset.kind === 'skill'
    if (skill === this.data.skill) return
    const available = this._availableCategories || []
    const categories = available.filter(category => isSkillCategory(category) === skill)
    this.setData({
      skill,
      categories,
      catIndex: categories.length === 1 ? 0 : -1,
      condKey: '',
      activePreset: '',
      aiParsedTip: ''
    })
  },

  toggleMore() { this.setData({ showMore: !this.data.showMore }) },

  onMin(e) {
    const budgetMin = e.detail.value
    this.setData({
      budgetMin,
      budgetSummary: formatWantedBudget({ budgetMin, budgetMax: this.data.budgetMax || budgetMin })
    })
  },

  onMax(e) {
    const budgetMax = e.detail.value
    this.setData({
      budgetMax,
      budgetSummary: formatWantedBudget({ budgetMin: this.data.budgetMin, budgetMax: budgetMax || this.data.budgetMin })
    })
  },

  onCat(e) { this.setData({ catIndex: Number(e.detail.value) }) },
  onCond(e) { this.setData({ condKey: e.currentTarget.dataset.key }) },
  onDesc(e) { this.setData({ description: e.detail.value }) },

  onPhone(e) {
    const phone = e.detail.value
    this.setData({ phone, contactSummary: computeContactSummary(phone, this.data.wechat, this.data.qq, this.data.hasPhone) })
  },
  onWechat(e) {
    const wechat = e.detail.value
    this.setData({ wechat, contactSummary: computeContactSummary(this.data.phone, wechat, this.data.qq, this.data.hasPhone) })
  },
  onQq(e) {
    const qq = e.detail.value
    this.setData({ qq, contactSummary: computeContactSummary(this.data.phone, this.data.wechat, qq, this.data.hasPhone) })
  },
  onDelivery(e) { this.setData({ deliveryType: e.currentTarget.dataset.type }) },

  async onAiParse() {
    const text = (this.data.rawText || this.data.kw || '').trim()
    if (text.length < 2) {
      wx.showToast({ title: '先写一句话描述需求', icon: 'none' })
      return
    }
    if (this.data.aiParsing) return
    if (!app.globalData.token) {
      wx.showToast({ title: '登录后可用 AI 整理，或直接点发布', icon: 'none' })
      return
    }
    this.setData({ aiParsing: true })
    try {
      const d = await api.post('/ai/wanted-parse', {
        text,
        kind: this.data.skill ? 'skill' : 'item'
      })
      const patch = {
        aiRiskLevel: d.riskLevel || '',
        aiRiskReason: d.riskReason || ''
      }
      if (d.title) {
        patch.kw = String(d.title).slice(0, 40)
        this._manualKw = true
      }
      if (d.description) {
        patch.description = String(d.description).slice(0, 200)
      }
      const nextMin = d.budgetMin && Number(d.budgetMin) > 0 ? String(d.budgetMin) : ''
      const nextMax = d.budgetMax && Number(d.budgetMax) > 0 ? String(d.budgetMax) : ''
      patch.budgetMin = nextMin
      patch.budgetMax = nextMax
      patch.budgetSummary = formatWantedBudget({ budgetMin: nextMin, budgetMax: nextMax })

      if (!this.data.skill && d.condLevel) {
        const validCond = this.data.conds.some(c => c.key === d.condLevel)
        if (validCond) patch.condKey = d.condLevel
      }
      if (d.categoryId || d.categoryName) {
        let idx = this.data.categories.findIndex(c => d.categoryId && String(c.id) === String(d.categoryId))
        if (idx < 0 && d.categoryName) {
          idx = this.data.categories.findIndex(c => c.name === d.categoryName)
        }
        if (idx >= 0) patch.catIndex = idx
      }
      patch.aiParsedTip = d.source === 'AI' ? '已整理好标题和预算，可直接发布或展开微调' : '已按规则整理，可直接发布或展开微调'
      this.setData(patch)
    } catch (e) {
      wx.showToast({ title: e.message || 'AI 整理暂不可用，可直接发布', icon: 'none' })
    } finally {
      this.setData({ aiParsing: false })
    }
  },

  async submit() {
    if (this._submitting || this.data.loadingCategories) return
    const { rawText, kw, budgetMin, budgetMax, catIndex, categories, deliveryType, phone, wechat, qq, description } = this.data
    const rawTrim = (rawText || '').trim()
    const kwTrim = (kw || '').trim()
    const title = (kwTrim || rawTrim).slice(0, 40)
    if (title.length < 2) {
      wx.showToast({ title: '请至少输入 2 个字描述需求', icon: 'none' })
      return
    }

    const hasMin = String(budgetMin || '').trim() !== ''
    const hasMax = String(budgetMax || '').trim() !== ''
    if (hasMax && (!Number.isFinite(Number(budgetMax)) || Number(budgetMax) <= 0)) {
      wx.showToast({ title: '请填写有效的最高预算', icon: 'none' })
      return
    }
    if (hasMin && (!Number.isFinite(Number(budgetMin)) || Number(budgetMin) <= 0)) {
      wx.showToast({ title: '请填写有效的最低预算', icon: 'none' })
      return
    }
    if (hasMin && hasMax && Number(budgetMin) > Number(budgetMax)) {
      wx.showToast({ title: '预算下限不能高于上限', icon: 'none' })
      return
    }

    const cleanPhone = (phone || '').trim()
    if (cleanPhone && !PHONE_RE.test(cleanPhone)) {
      wx.showToast({ title: '请填写 11 位手机号', icon: 'none' })
      return
    }

    let resolvedCategoryId
    if (catIndex >= 0 && categories[catIndex]) {
      resolvedCategoryId = String(categories[catIndex].id)
    } else if (categories.length) {
      const otherCat = categories.find(c => /其他/.test(c.name || '')) || categories[0]
      resolvedCategoryId = String(otherCat.id)
    }

    const cleanDesc = (description || '').trim() || (rawTrim && rawTrim !== title ? rawTrim.slice(0, 200) : '')

    this._submitting = true
    try {
      if (!(await requireLogin('submit-wanted', { requirePhone: true }))) return
      this.setData({ submitting: true })
      const effectiveMax = hasMax ? Number(budgetMax) : (hasMin ? Number(budgetMin) : null)
      const body = {
        title,
        ...(resolvedCategoryId ? { categoryId: resolvedCategoryId } : {}),
        ...(hasMin ? { budgetMin: String(Number(budgetMin).toFixed(2)) } : {}),
        ...(effectiveMax ? { budgetMax: String(effectiveMax.toFixed(2)) } : {}),
        deliveryType: deliveryType || 'MEET',
        ...(this.data.condKey && !this.data.skill ? { condLevel: this.data.condKey } : {}),
        ...(cleanDesc ? { description: cleanDesc } : {}),
        ...(cleanPhone ? { phone: cleanPhone } : {}),
        ...(wechat.trim() ? { wechat: wechat.trim() } : {}),
        ...(qq.trim() ? { qq: qq.trim() } : {})
      }
      await api.post('/wanted', body)
      wx.showToast({ title: '已发布', icon: 'success' })
      app.globalData.wantedResetFilter = true
      setTimeout(() => wx.switchTab({ url: '/pages/wanted/index' }), 800)
    } catch (e) {
      if (e.code === 1108) {
        resetPhoneCheck()
        wx.showToast({ title: '发布前请先完成手机号授权', icon: 'none' })
        setTimeout(() => { requireLogin('submit-wanted', { requirePhone: true }) }, 600)
        return
      }
      if (e.code === 1007 && app.globalData.school && app.globalData.school.id) {
        try {
          const d = await api.put('/user/school', { schoolId: app.globalData.school.id })
          if (d && d.token) app.setToken(d.token)
          wx.showToast({ title: '学校信息已同步，正在重新发布…', icon: 'none' })
          setTimeout(() => this.submit(), 700)
        } catch (e2) {
          wx.showToast({ title: '请先选择学校', icon: 'none' })
          setTimeout(() => wx.navigateTo({ url: '/pages/school-select/index?from=submit' }), 600)
        }
        return
      }
      wx.showToast({ title: e.message || '发布失败', icon: 'none' })
    } finally {
      this._submitting = false
      this.setData({ submitting: false })
    }
  }
})
