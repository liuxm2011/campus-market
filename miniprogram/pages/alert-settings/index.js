const { api, requireLogin, isLoggedIn } = require('../../utils/request')
const config = require('../../utils/config')
const app = getApp()

Page({
  data: {
    settings: null,       // Settings{enabled, quietStart, quietEnd, dailyLimit}——null 才是未加载
    keywords: [],
    categories: [],
    limits: {},
    allCategories: [],
    catPickerIndex: -1,
    newKeyword: '',
    saving: false,
    guest: false,
    loading: true,
    error: false,
    categoryError: false,
    wxTemplateReady: false
  },

  onShow() {
    if (!isLoggedIn()) {
      this.setData({ guest: true, loading: false, error: false })
      return
    }
    const template = config.SUBSCRIBE_TMPL_PRICE_DROP
    this.setData({
      guest: false,
      wxTemplateReady: !app.globalData.demoMode && !!template && template !== 'REPLACE_WITH_REAL_TEMPLATE_ID'
    })
    this.load()
    this.loadCategories()
  },

  onLoginTap() {
    requireLogin(null)
  },

  load() {
    // M05 契约：{ settings, keywords, categories, limits }——没有 allCategories，
    // 全量分类走 /categories（CategoryVO.Item：id/name/icon/onSaleCount）
    if (!app.globalData.token) return
    this.setData({ loading: !this.data.settings, error: false })
    api.get('/subscriptions').then(d => {
      this.setData({
        settings: d.settings,
        keywords: d.keywords || [],
        categories: d.categories || [],
        limits: d.limits || {},
        loading: false
      })
    }).catch(e => {
      this.setData({ loading: false, error: !this.data.settings })
      wx.showToast({ title: e.message || '加载失败', icon: 'none' })
    })
  },

  loadCategories() {
    api.get('/categories').then(c => {
      this.setData({ allCategories: c.list || [], categoryError: false })
    }).catch(() => this.setData({ categoryError: true }))
  },

  /** 总开关（§10.8：不承诺「开了就推」，文案是「额度+站内兜底」） */
  async onToggle(e) {
    if (this.data.saving || !this.data.settings) return
    const previous = this.data.settings.enabled
    const enabled = e.detail.value ? 1 : 0
    this.setData({ 'settings.enabled': enabled, saving: true })
    try {
      await api.put('/subscriptions/settings', { enabled: !!enabled })
      wx.showToast({ title: enabled ? '已开启' : '已关闭', icon: 'none' })
    } catch (err) {
      this.setData({ 'settings.enabled': previous })
      wx.showToast({ title: err.message || '保存失败', icon: 'none' })
    } finally {
      this.setData({ saving: false })
    }
  },

  /** 订阅消息授权 → 额度上报（M09）。QuotaResult 契约：templateKey / remainCount */
  onWxSubscribe() {
    if (!this.data.wxTemplateReady) return
    // 模板 ID 集中在 utils/config.js（提审前替换占位，T1）
    const TEMPLATE_ID = config.SUBSCRIBE_TMPL_PRICE_DROP
    wx.requestSubscribeMessage({
      tmplIds: [TEMPLATE_ID],
      complete: r => {
        // 明确同意才累计一条授权额度。
        const key = r[TEMPLATE_ID]
        if (key === 'accept') {
          api.post('/subscriptions/wx-quota', { templateKey: 'PRICE_DROP' })
            .then(d => wx.showToast({ title: `授权成功，剩 ${d.remainCount} 次`, icon: 'none' }))
            .catch(e => wx.showToast({ title: e.message || '上报失败', icon: 'none' }))
        }
      }
    })
  },

  onKwInput(e) { this.setData({ newKeyword: e.detail.value }) },

  async onAddKeyword() {
    const kw = this.data.newKeyword.trim()
    if (!kw) {
      wx.showToast({ title: '请输入关键词', icon: 'none' })
      return
    }
    if (kw.length < 2 || kw.length > 20) {
      wx.showToast({ title: '关键词 2-20 字', icon: 'none' }); return
    }
    try {
      await api.post('/subscriptions', { type: 'KEYWORD', keyword: kw })
      this.setData({ newKeyword: '' })
      wx.showToast({ title: '已添加关键词', icon: 'success' })
      this.load()
    } catch (e) {
      wx.showToast({ title: e.message || '添加失败', icon: 'none' })
    }
  },

  /** 选完分类立即提交（picker bindchange 直接消费索引，不留死按钮） */
  async onCatPick(e) {
    const idx = Number(e.detail.value)
    this.setData({ catPickerIndex: idx })
    const cat = this.data.allCategories[idx]
    if (!cat) return
    // 已订阅的去重（后端「重复返回既有行」，但前端提前拦一次省请求）
    if (this.data.categories.some(s => String(s.targetId) === String(cat.id))) {
      wx.showToast({ title: '已订阅该分类', icon: 'none' })
      this.setData({ catPickerIndex: -1 })
      return
    }
    try {
      await api.post('/subscriptions', { type: 'CATEGORY', targetId: cat.id })
      wx.showToast({ title: '已添加', icon: 'none' })
      this.setData({ catPickerIndex: -1 })
      this.load()
    } catch (err) {
      wx.showToast({ title: err.message || '添加失败', icon: 'none' })
    }
  },

  onRemove(e) {
    const { id, label } = e.currentTarget.dataset
    wx.showModal({
      title: '移除提醒',
      content: label ? `确定移除「${label}」提醒吗？` : '确定移除这条提醒吗？',
      confirmText: '移除',
      confirmColor: '#A74327',
      success: async res => {
        if (!res.confirm) return
        try {
          await api.del(`/subscriptions/${id}`)
          wx.showToast({ title: '已删除，提醒同步关闭', icon: 'none' })
          this.load()
        } catch (err) {
          wx.showToast({ title: err.message || '删除失败', icon: 'none' })
        }
      }
    })
  }
})
