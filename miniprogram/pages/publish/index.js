const { api, upload, requireLogin, consumeAfterLogin, resetPhoneCheck, imgUrl } = require('../../utils/request')
const { isSkillCategory } = require('../../utils/wanted-category')
const app = getApp()

const COND_LEVEL_NAMES = ['NEW', 'LIKE_NEW', 'LIGHT_USED', 'HEAVY_USED']
const PHONE_RE = /^1[3-9]\d{9}$/
const NOT_ITEM_NOTICE = '没能从这张图里识别出商品，它看起来不是商品实物照片。请手动填写标题和价格，或换一张实物图再识别'
const AI_FAILED_NOTICE = 'AI 暂时无法识别这张图片，请手动填写标题和价格'

function computeContactSummary(contact, hasPhone) {
  const c = contact || {}
  const parts = []
  if ((c.phone || '').trim()) parts.push('手机号')
  if ((c.wechat || '').trim()) parts.push('微信号')
  if ((c.qq || '').trim()) parts.push('QQ')
  if (parts.length) return `已填 ${parts.join(' / ')}`
  if (hasPhone) return '默认使用已绑定手机号'
  return '默认使用账号资料 / 可点右侧补充'
}

function buildPriceHints(minVal, maxVal) {
  const out = []
  for (const raw of [minVal, maxVal]) {
    const num = Math.round(Number(raw))
    if (Number.isFinite(num) && num > 0 && !out.includes(num)) out.push(num)
  }
  return out
}

function blankForm() {
  return {
    images: [],
    title: '',
    description: '',
    catIndex: -1,
    condIndex: 1,
    deliveryType: 'MEET',
    meetPlace: '',
    contact: { phone: '', wechat: '', qq: '' },
    origPrice: '',
    price: '',
    negotiable: false,
    showMore: false,
    showContactEdit: false,
    aiStatusText: '',
    aiNoticeText: '',
    aiPriceHints: [],
    aiRiskLevel: '',
    aiRiskReason: ''
  }
}

Page({
  data: {
    ...blankForm(),
    editId: null,
    fromWanted: null,
    formOpen: false,
    loadError: false,
    categories: [],
    condLevels: ['全新', '几乎全新', '轻微使用', '明显使用'],
    aiQuota: null,
    aiSuggesting: false,
    submitting: false,
    loading: false,
    hasPhone: false,
    contactSummary: computeContactSummary({}, false)
  },

  onLoad(options = {}) {
    this._uploadedCache = {}
    this._aiFilled = { title: false, description: false }
    this.setData({
      editId: options.id || null,
      fromWanted: options.fromWanted || null,
      formOpen: !!(options.id || options.fromWanted || options.categoryId)
    })
    this.bootstrap(options)
  },

  onShow() {
    if (typeof this.getTabBar === 'function' && this.getTabBar()) {
      this.getTabBar().setData({ selected: 2 })
      this.getTabBar().syncUnread()
    }
    const preset = app.globalData.publishPreset
    if (preset) {
      app.globalData.publishPreset = null
      this._uploadedCache = {}
      this._aiFilled = { title: false, description: false }
      this.setData({
        ...blankForm(),
        formOpen: true,
        editId: preset.editId || null,
        fromWanted: preset.fromWanted || null,
        contactSummary: computeContactSummary({}, this.data.hasPhone)
      })
      this.bootstrap(preset)
    }
    if (app.globalData.token) {
      this.loadQuota()
      this.loadContactPrefill()
    }
    if (consumeAfterLogin() === 'submit-publish' && this.data.formOpen) this.submit()
  },

  showChooser() {
    if (this.data.submitting) return
    const reset = this.data.editId || this.data.fromWanted ? blankForm() : {}
    if (this.data.editId || this.data.fromWanted) {
      this._uploadedCache = {}
      this._aiFilled = { title: false, description: false }
    }
    this.setData({ ...reset, formOpen: false, editId: null, fromWanted: null })
  },

  openProductForm() {
    this.setData({ formOpen: true })
    if (!this.data.categories.length && !this.data.loading) this.bootstrap()
  },

  openWantedForm(e) {
    const kind = e.currentTarget.dataset.kind
    wx.navigateTo({ url: `/pages/publish-wanted/index?kind=${kind}` })
  },

  retryBootstrap() { this.bootstrap(this._lastOptions) },

  bootstrap(options = {}) {
    this._lastOptions = options
    const sequence = (this._loadSequence || 0) + 1
    this._loadSequence = sequence
    this.setData({ loading: true, loadError: false })
    const editId = this.data.editId
    api.get('/categories').then(d => {
      if (this._loadSequence !== sequence) return
      const allCategories = d.list || d
      const categories = allCategories.filter(category => !isSkillCategory(category))
      const selectedId = options.categoryId || this.data.categories[this.data.catIndex]?.id
      const catIndex = categories.findIndex(category => String(category.id) === String(selectedId))
      this.setData({ categories, catIndex, loading: !!editId })
      if (editId) {
        return api.get(`/products/${editId}`).then(p => {
          if (this._loadSequence !== sequence || this.data.editId !== editId) return
          const editCategories = allCategories.filter(category => !isSkillCategory(category) || String(category.id) === String(p.categoryId))
          const condName = p.condLevel || ''
          let condIndex = this.data.condLevels.indexOf(p.condText || p.condLevelText || '')
          if (condIndex < 0) condIndex = COND_LEVEL_NAMES.indexOf(condName)
          const imgs = (p.images || []).map(im => imgUrl(typeof im === 'string' ? im : im.url))
          const numPrice = Number(p.price)
          const isNegotiable = !Number.isFinite(numPrice) || numPrice <= 0
          this._uploadedCache = {}
          this._aiFilled = { title: false, description: false }
          this.setData({
            images: imgs,
            title: p.title || '',
            description: p.description || '',
            categories: editCategories,
            catIndex: editCategories.findIndex(category => String(category.id) === String(p.categoryId)),
            condIndex: Math.max(0, condIndex),
            deliveryType: p.deliveryType || 'MEET',
            meetPlace: p.meetPlace || '',
            origPrice: p.origPrice ? String(p.origPrice) : '',
            price: isNegotiable ? '' : String(p.price),
            negotiable: isNegotiable,
            showMore: true,
            contact: { phone: '', wechat: '', qq: '' },
            contactSummary: computeContactSummary({}, this.data.hasPhone),
            loading: false
          })
          this.loadContactPrefill()
        })
      }
      if (app.globalData.token) {
        this.loadQuota()
      }
    }).catch(e => {
      if (this._loadSequence !== sequence) return
      this.setData({ loading: false, loadError: true })
      wx.showToast({ title: e.message || '加载失败', icon: 'none' })
    })
  },

  loadContactPrefill() {
    if (!app.globalData.token) return
    api.get('/user/me').then(d => {
      if (!d) return
      const hasPhone = !!d.hasPhone
      const c = this.data.contact || {}
      const wechat = d.wechat || ''
      const qq = d.qq || ''
      const nextContact = (!c.phone && !c.wechat && !c.qq && (wechat || qq))
        ? { ...c, wechat, qq }
        : c
      this.setData({
        hasPhone,
        contact: nextContact,
        contactSummary: computeContactSummary(nextContact, hasPhone)
      })
    }).catch(() => {})
  },

  loadQuota() {
    if (!app.globalData.token || this.data.aiQuota || this._quotaLoading) return
    this._quotaLoading = true
    api.get('/ai/quota')
      .then(q => {
        this._quotaLoading = false
        this.setData({ aiQuota: q })
      })
      .catch(() => { this._quotaLoading = false })
  },

  /* ---------------- 表单交互 ---------------- */

  choose() {
    if (this.data.images.length >= 9) return
    const wasEmpty = this.data.images.length === 0
    wx.chooseMedia({
      count: 9 - this.data.images.length,
      mediaType: ['image'],
      success: r => {
        const added = r.tempFiles.map(f => f.tempFilePath)
        this.setData({ images: this.data.images.concat(added) })
        if (wasEmpty && added.length && !this.data.editId && app.globalData.token && (!this.data.aiQuota || this.data.aiQuota.enabled !== false)) {
          this.runAiSuggest({ auto: true })
        }
      }
    })
  },

  remove(e) {
    const images = this.data.images.slice()
    images.splice(e.currentTarget.dataset.idx, 1)
    const patch = { images }
    if (!images.length) {
      patch.aiStatusText = ''
      patch.aiNoticeText = ''
      patch.aiPriceHints = []
      patch.aiRiskLevel = ''
      patch.aiRiskReason = ''
    }
    this.setData(patch)
  },

  onTitle(e) {
    this._aiFilled = { ...(this._aiFilled || {}), title: false }
    this.setData({ title: e.detail.value })
  },
  onDesc(e) {
    this._aiFilled = { ...(this._aiFilled || {}), description: false }
    this.setData({ description: e.detail.value })
  },
  onOrig(e) { this.setData({ origPrice: e.detail.value }) },
  onPrice(e) {
    const val = e.detail.value
    this.setData({ price: val, negotiable: val ? false : this.data.negotiable })
  },
  onToggleNegotiable() {
    const next = !this.data.negotiable
    this.setData({ negotiable: next, ...(next ? { price: '' } : {}) })
  },
  onPickPriceHint(e) {
    const p = e.currentTarget.dataset.price
    if (p) this.setData({ price: String(p), negotiable: false })
  },
  toggleMore() { this.setData({ showMore: !this.data.showMore }) },
  toggleContactEdit() { this.setData({ showContactEdit: !this.data.showContactEdit }) },
  onMeet(e) { this.setData({ meetPlace: e.detail.value }) },
  onCat(e) { this.setData({ catIndex: Number(e.detail.value) }) },
  onCondTap(e) { this.setData({ condIndex: Number(e.currentTarget.dataset.idx) }) },
  onDelivery(e) { this.setData({ deliveryType: e.currentTarget.dataset.type }) },
  onContactPhone(e) {
    const next = { ...this.data.contact, phone: e.detail.value }
    this.setData({ 'contact.phone': e.detail.value, contactSummary: computeContactSummary(next, this.data.hasPhone) })
  },
  onContactWechat(e) {
    const next = { ...this.data.contact, wechat: e.detail.value }
    this.setData({ 'contact.wechat': e.detail.value, contactSummary: computeContactSummary(next, this.data.hasPhone) })
  },
  onContactQq(e) {
    const next = { ...this.data.contact, qq: e.detail.value }
    this.setData({ 'contact.qq': e.detail.value, contactSummary: computeContactSummary(next, this.data.hasPhone) })
  },

  onAiSuggest() {
    if (!this.data.images.length) {
      wx.showToast({ title: '先选 1 张图再让 AI 识别', icon: 'none' })
      return
    }
    this.runAiSuggest({ auto: false })
  },

  async runAiSuggest({ auto = false } = {}) {
    if (!this.data.images.length || this.data.aiSuggesting) return
    const firstPath = this.data.images[0]
    this.setData({ aiSuggesting: true })
    try {
      this._uploadedCache = this._uploadedCache || {}
      let uploadedUrl = this._uploadedCache[firstPath]
      if (!uploadedUrl) {
        const m = typeof firstPath === 'string' ? firstPath.match(/^(?:https?:\/\/[^/]+)?(\/mk\/upload\/.+)$/) : null
        if (m) {
          uploadedUrl = m[1]
        } else {
          const up = await upload(firstPath)
          uploadedUrl = up.url
          this._uploadedCache[firstPath] = uploadedUrl
        }
      }
      const d = await api.post('/ai/publish-suggest', {
        imageUrl: uploadedUrl,
        categoryId: this.data.catIndex >= 0 && this.data.categories[this.data.catIndex] ? this.data.categories[this.data.catIndex].id : null,
        categoryName: this.data.catIndex >= 0 && this.data.categories[this.data.catIndex] ? this.data.categories[this.data.catIndex].name : '',
        titleDraft: this.data.title,
        condLevel: COND_LEVEL_NAMES[this.data.condIndex] || 'LIKE_NEW',
        deliveryType: this.data.deliveryType,
        meetPlace: this.data.meetPlace
      })
      if (d.recognized === false) {
        this.applyUnrecognized(d.source === 'AI' ? NOT_ITEM_NOTICE : AI_FAILED_NOTICE, d.source === 'AI')
        return
      }
      const patch = { aiNoticeText: '' }
      this._aiFilled = this._aiFilled || { title: false, description: false }
      if (d.title && (!auto || !this.data.title.trim() || this._aiFilled.title)) {
        patch.title = String(d.title).slice(0, 30)
        this._aiFilled.title = true
      }
      if (d.description && (!auto || !this.data.description.trim() || this._aiFilled.description)) {
        patch.description = String(d.description).slice(0, 500)
        this._aiFilled.description = true
      }
      if (d.categoryId || d.categoryName) {
        let idx = this.data.categories.findIndex(c => d.categoryId && String(c.id) === String(d.categoryId))
        if (idx < 0 && d.categoryName) {
          idx = this.data.categories.findIndex(c => c.name === d.categoryName)
        }
        if (idx >= 0) patch.catIndex = idx
      }
      if (d.condLevel) {
        const ci = COND_LEVEL_NAMES.indexOf(d.condLevel)
        if (ci >= 0) patch.condIndex = ci
      }
      patch.aiPriceHints = buildPriceHints(d.priceMin, d.priceMax)
      patch.aiRiskLevel = d.riskLevel || ''
      patch.aiRiskReason = d.riskReason || ''
      patch.aiStatusText = 'AI 已帮你填好信息，可直接微调'
      this.setData(patch)
      if (!auto) {
        wx.showToast({ title: 'AI 已更新', icon: 'none' })
      }
    } catch (e) {
      this.applyUnrecognized(e.code === 6002 ? (e.message || AI_FAILED_NOTICE) : AI_FAILED_NOTICE, false)
    } finally {
      this.setData({ aiSuggesting: false })
    }
  },

  applyUnrecognized(text, clearFilled) {
    const patch = { aiNoticeText: text, aiStatusText: '', aiPriceHints: [], aiRiskLevel: '', aiRiskReason: '' }
    if (clearFilled) {
      const filled = this._aiFilled || {}
      if (filled.title) patch.title = ''
      if (filled.description) patch.description = ''
      this._aiFilled = { title: false, description: false }
    }
    this.setData(patch)
    wx.showToast({ title: '无法识别图片，请手动填写', icon: 'none', duration: 2500 })
  },

  /* ---------------- 提交 ---------------- */

  async submit() {
    if (this._submitting) return
    const { images, title, description, catIndex, categories, price, origPrice,
            negotiable, deliveryType, meetPlace, contact } = this.data
    if (!images.length) { wx.showToast({ title: '至少拍 1 张图', icon: 'none' }); return }
    const cleanTitle = title.trim()
    if (!cleanTitle) { wx.showToast({ title: '请填写标题', icon: 'none' }); return }
    if (cleanTitle.length < 2) { wx.showToast({ title: '标题至少 2 个字', icon: 'none' }); return }
    if (!negotiable && (!price || !Number.isFinite(Number(price)) || Number(price) <= 0)) {
      wx.showToast({ title: '请填写售价，或选择面议', icon: 'none' })
      return
    }

    const phone = (contact.phone || '').trim()
    const wechat = (contact.wechat || '').trim()
    const qq = (contact.qq || '').trim()
    if (phone && !PHONE_RE.test(phone)) { wx.showToast({ title: '请填写 11 位手机号', icon: 'none' }); return }

    let resolvedCategoryId = null
    if (catIndex >= 0 && categories[catIndex]) {
      resolvedCategoryId = categories[catIndex].id
    } else if (categories.length) {
      const otherCat = categories.find(c => /其他/.test(c.name || ''))
      if (otherCat) resolvedCategoryId = otherCat.id
    }

    this._submitting = true
    try {
      if (!(await requireLogin('submit-publish', { requirePhone: true }))) return

      this.setData({ submitting: true })
      wx.showLoading({ title: '发布中…' })
      const cache = this._uploadedCache || {}
      const urls = []
      for (const path of images) {
        if (cache[path]) { urls.push(cache[path]); continue }
        const m = typeof path === 'string' ? path.match(/^(?:https?:\/\/[^/]+)?(\/mk\/upload\/.+)$/) : null
        if (m) { urls.push(m[1]); continue }
        const d = await upload(path)
        cache[path] = d.url
        urls.push(d.url)
      }
      const contactObj = {
        ...(phone ? { phone } : {}),
        ...(wechat ? { wechat } : {}),
        ...(qq ? { qq } : {})
      }
      const body = {
        images: urls,
        title: cleanTitle,
        description: (description || '').trim(),
        categoryId: resolvedCategoryId,
        condLevel: COND_LEVEL_NAMES[this.data.condIndex] || 'LIKE_NEW',
        deliveryType: deliveryType || 'MEET',
        meetPlace: deliveryType === 'MEET' ? (meetPlace || '').trim() : '',
        origPrice: origPrice ? Number(origPrice) : null,
        price: negotiable ? '0' : String(Number(price)),
        ...(Object.keys(contactObj).length ? { contact: contactObj } : {})
      }
      const editId = this.data.editId
      const fromWanted = this.data.fromWanted
      if (editId) {
        await api.put(`/products/${editId}`, body)
      } else {
        await api.post('/products', body)
      }
      wx.hideLoading()
      wx.showToast({ title: editId ? '已保存' : '已发布', icon: 'success' })
      this._uploadedCache = {}
      this._aiFilled = { title: false, description: false }
      this.setData({
        ...blankForm(),
        formOpen: false,
        editId: null,
        fromWanted: null,
        contactSummary: computeContactSummary({}, this.data.hasPhone)
      })
      setTimeout(() => {
        if (fromWanted) {
          wx.switchTab({ url: '/pages/wanted/index' })
        } else {
          wx.redirectTo({ url: '/pages/my-listings/index' })
        }
      }, 700)
    } catch (e) {
      wx.hideLoading()
      if (e.code === 1108) {
        resetPhoneCheck()
        wx.showToast({ title: '发布前请先完成手机号授权', icon: 'none' })
        setTimeout(() => { requireLogin('submit-publish', { requirePhone: true }) }, 600)
        return
      }
      if (e.code === 1007 && app.globalData.school && app.globalData.school.id) {
        try {
          const d = await api.put('/user/school', { schoolId: app.globalData.school.id })
          if (d && d.token) app.setToken(d.token)
          wx.hideLoading()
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
