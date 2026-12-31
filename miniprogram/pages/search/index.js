const { api, imgUrl, requireLogin, isLoggedIn } = require('../../utils/request')
const { ROUTES } = require('../../utils/routes')
const { isSkillCategory } = require('../../utils/wanted-category')
const fmt = require('../../utils/fmt')

const HISTORY_KEY = 'mk_search_history'
const ALL_CATEGORY = { id: '', name: '全部分类' }
const SORTS = [
  { value: 'NEW', name: '最新发布' },
  { value: 'PRICE_ASC', name: '价格从低到高' },
  { value: 'PRICE_DESC', name: '价格从高到低' }
]
const CONDITIONS = [
  { value: '', name: '全部成色' },
  { value: 'NEW,LIKE_NEW', name: '几乎全新' },
  { value: 'LIGHT_USED', name: '轻微使用' },
  { value: 'HEAVY_USED', name: '明显使用' }
]
const PRICES = [
  { name: '全部价格' },
  { name: '¥50 以下', priceMax: '50' },
  { name: '¥50–200', priceMin: '50', priceMax: '200' },
  { name: '¥200 以上', priceMin: '200' }
]

Page({
  data: {
    kw: '',
    activeKw: '',
    categories: [ALL_CATEGORY],
    categoryId: '',
    categoryIndex: 0,
    sortOptions: SORTS,
    conditionOptions: CONDITIONS,
    priceOptions: PRICES,
    sortIndex: 0,
    conditionIndex: 0,
    priceIndex: 0,
    activeFilterCount: 0,
    showFilters: false,
    products: [],
    total: null,
    cursor: '',
    hasMore: false,
    loading: false,
    loadingMore: false,
    loadError: false,
    searched: false,
    history: [],
    showLoginModal: false
  },

  onLoad(options = {}) {
    const appData = getApp().globalData
    const history = appData.demoMode ? appData.demoSearchHistory : wx.getStorageSync(HISTORY_KEY)
    let rawKw = String(options.kw || '')
    try { rawKw = decodeURIComponent(rawKw) } catch (e) {}
    const kw = rawKw.trim().slice(0, 50)
    const categoryId = /^\d+$/.test(String(options.categoryId || '')) ? String(options.categoryId) : ''
    this.setData({ kw, categoryId, history: Array.isArray(history) ? history : [] })
    api.get('/categories').then(data => {
      const itemCategories = (data.list || data).filter(category => !isSkillCategory(category) || String(category.id) === this.data.categoryId)
      const categories = [ALL_CATEGORY, ...itemCategories]
      const categoryIndex = Math.max(0, categories.findIndex(cat => String(cat.id) === this.data.categoryId))
      this.setData({
        categories,
        categoryIndex,
        activeFilterCount: this.calcActiveFilterCount({ categoryIndex })
      })
    }).catch(() => {})
    if (kw || categoryId || options.browse) this.search(kw)
  },

  calcActiveFilterCount(overrides = {}) {
    const state = { ...this.data, ...overrides }
    let count = 0
    if (state.sortIndex > 0) count += 1
    if (state.conditionIndex > 0) count += 1
    if (state.priceIndex > 0) count += 1
    if (state.activeKw && state.categoryIndex > 0) count += 1
    return count
  },

  onInput(e) { this.setData({ kw: e.detail.value }) },
  onConfirm() { this.search(this.data.kw, true) },
  onHistory(e) { this.search(e.currentTarget.dataset.kw, true) },

  onClearKw() {
    this._sequence = (this._sequence || 0) + 1
    this.setData({
      kw: '',
      activeKw: '',
      searched: false,
      loading: false,
      loadingMore: false,
      loadError: false,
      products: [],
      total: null,
      cursor: '',
      hasMore: false,
      activeFilterCount: this.calcActiveFilterCount({ activeKw: '' })
    })
  },

  browseAll() {
    this.setData({
      categoryIndex: 0,
      categoryId: '',
      activeFilterCount: this.calcActiveFilterCount({ categoryIndex: 0, activeKw: '' })
    })
    this.search('')
  },

  toggleFilters() { this.setData({ showFilters: !this.data.showFilters }) },

  selectCategory(e) {
    const categoryIndex = Number(e.detail.value)
    this.setData({
      categoryIndex,
      categoryId: String(this.data.categories[categoryIndex].id),
      activeFilterCount: this.calcActiveFilterCount({ categoryIndex })
    })
    this.search(this.data.activeKw)
  },

  onTapCategoryPill(e) {
    const categoryIndex = Number(e.currentTarget.dataset.index)
    const cat = this.data.categories[categoryIndex]
    if (!cat) return
    this.setData({
      categoryIndex,
      categoryId: String(cat.id),
      activeFilterCount: this.calcActiveFilterCount({ categoryIndex })
    })
    this.search(this.data.activeKw)
  },

  chooseCategory(e) {
    const categoryId = String(e.currentTarget.dataset.id)
    const categoryIndex = this.data.categories.findIndex(cat => String(cat.id) === categoryId)
    this.setData({
      categoryId,
      categoryIndex,
      activeFilterCount: this.calcActiveFilterCount({ categoryIndex, activeKw: '' })
    })
    this.search('')
  },

  selectSort(e) {
    const sortIndex = Number(e.detail.value)
    this.setData({ sortIndex, activeFilterCount: this.calcActiveFilterCount({ sortIndex }) })
    this.search(this.data.activeKw)
  },

  selectCondition(e) {
    const conditionIndex = Number(e.detail.value)
    this.setData({ conditionIndex, activeFilterCount: this.calcActiveFilterCount({ conditionIndex }) })
    this.search(this.data.activeKw)
  },

  selectPrice(e) {
    const priceIndex = Number(e.detail.value)
    this.setData({ priceIndex, activeFilterCount: this.calcActiveFilterCount({ priceIndex }) })
    this.search(this.data.activeKw)
  },

  resetFilters() {
    const patch = {
      sortIndex: 0,
      conditionIndex: 0,
      priceIndex: 0,
      activeFilterCount: 0
    }
    if (this.data.activeKw) {
      patch.categoryIndex = 0
      patch.categoryId = ''
    }
    this.setData(patch)
    this.search(this.data.activeKw)
  },

  clearHistory() {
    const appData = getApp().globalData
    if (appData.demoMode) appData.demoSearchHistory = []
    else wx.removeStorageSync(HISTORY_KEY)
    this.setData({ history: [] })
  },

  saveHistory(kw) {
    const history = [kw, ...this.data.history.filter(word => word !== kw)].slice(0, 10)
    const appData = getApp().globalData
    if (appData.demoMode) appData.demoSearchHistory = history
    else wx.setStorageSync(HISTORY_KEY, history)
    this.setData({ history })
  },

  retry() { this.search(this.data.activeKw) },

  search(kw, remember = false) {
    const activeKw = String(kw || '').trim().slice(0, 50)
    if (activeKw && remember) this.saveHistory(activeKw)
    this.setData({
      kw: activeKw,
      activeKw,
      activeFilterCount: this.calcActiveFilterCount({ activeKw }),
      searched: true,
      loading: true,
      loadingMore: false,
      loadError: false,
      products: [],
      cursor: '',
      hasMore: false,
      total: null
    })
    this.load(false)
  },

  async load(append) {
    const { activeKw, categoryId, sortIndex, conditionIndex, priceIndex, cursor } = this.data
    const sequence = (this._sequence || 0) + 1
    this._sequence = sequence
    try {
      const price = PRICES[priceIndex]
      const data = await api.get(activeKw ? '/products/search' : '/products', {
        ...(activeKw ? { kw: activeKw } : {}),
        ...(categoryId ? { categoryId } : {}),
        ...(append && cursor ? { cursor } : {}),
        sort: SORTS[sortIndex].value,
        condLevels: CONDITIONS[conditionIndex].value || undefined,
        priceMin: price.priceMin,
        priceMax: price.priceMax
      })
      if (this._sequence !== sequence) return
      const items = (data.list || []).map(product => ({
        ...product,
        cover: imgUrl(product.cover),
        priceText: fmt.money(product.price),
        metaText: [product.sellerName || product.sellerNickname, product.meetPlace || product.place, fmt.timeHuman(product.createTime)].filter(Boolean).join(' · ')
      }))
      this.setData({
        products: append ? this.data.products.concat(items) : items,
        cursor: data.nextCursor || '',
        hasMore: !!data.hasMore,
        total: typeof data.total === 'number' ? data.total : null,
        loading: false,
        loadingMore: false
      })
    } catch (error) {
      if (this._sequence !== sequence) return
      this.setData({ loading: false, loadingMore: false, loadError: !append })
      if (append) wx.showToast({ title: error.message || '加载更多失败', icon: 'none' })
    }
  },

  onReachBottom() {
    if (!this.data.hasMore || this.data.loading || this.data.loadingMore) return
    this.setData({ loadingMore: true })
    this.load(true)
  },

  goDetail(e) {
    wx.navigateTo({ url: `${ROUTES.product}?id=${e.currentTarget.dataset.id}` })
  },

  async goPublishWanted() {
    const appData = getApp().globalData
    if (!appData.demoMode) {
      if (!isLoggedIn()) {
        this.setData({ showLoginModal: true })
        return
      }
      if (!(await requireLogin(null))) return
    }
    const { activeKw, categoryId } = this.data
    wx.navigateTo({ url: `/pages/publish-wanted/index?kw=${encodeURIComponent(activeKw)}&categoryId=${encodeURIComponent(categoryId)}` })
  },

  closeLoginModal() {
    this.setData({ showLoginModal: false })
  },

  goLoginFromModal() {
    this.setData({ showLoginModal: false })
    requireLogin(null)
  }
})
