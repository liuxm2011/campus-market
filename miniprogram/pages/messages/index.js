const { api, requireLogin } = require('../../utils/request')
const fmt = require('../../utils/fmt')
const { ROUTES } = require('../../utils/routes')
const app = getApp()

const TYPE_NAMES = { TRADE: '业务', SYSTEM: '系统', ALERT: '提醒' }
const TYPES = [
  { id: '', name: '全部' },
  ...Object.entries(TYPE_NAMES).map(([id, name]) => ({ id, name }))
]

function resolveNoticePath(targetPath) {
  if (!targetPath || typeof targetPath !== 'string') return ''
  const path = targetPath.trim()
  if (!path.startsWith('/pages/')) return ''
  if (path.startsWith(ROUTES.product) || path.startsWith(ROUTES.wanted)) return path
  if (path.startsWith('/pages/my-listings/') || path.startsWith('/pages/favorites/') || path.startsWith('/pages/settings/')) return path
  return ''
}

function formatNotice(notice) {
  const typeText = TYPE_NAMES[notice.type] || TYPES[Number(notice.type)]?.name || '通知'
  return {
    ...notice,
    typeText,
    timeText: fmt.timeHuman(notice.createdAt),
    resolvedUrl: resolveNoticePath(notice.targetPath)
  }
}

Page({
  data: {
    types: TYPES,
    type: '',
    list: [],
    cursor: '',
    hasMore: false,
    unreadCount: 0,
    loading: true,
    loadingMore: false,
    markingAll: false,
    error: false,
    guest: false
  },

  onShow() {
    if (!app.globalData.token) {
      this.noticeRequest = null
      this.setData({
        loading: false,
        loadingMore: false,
        guest: true,
        list: [],
        unreadCount: 0,
        hasMore: false
      })
      return
    }
    this.setData({ guest: false })
    this.loadUnread()
    this.refresh()
  },

  onLoginTap() {
    requireLogin(null)
  },

  loadUnread() {
    if (!app.globalData.token) return
    api.get('/messages/unread-count').then(unread => {
      if (!app.globalData.token) return
      const unreadCount = unread && typeof unread.total === 'number' ? unread.total : 0
      this.setData({ unreadCount })
    }).catch(() => {
      if (!app.globalData.token) return
      this.setData({ unreadCount: this.data.list.filter(item => !item.isRead).length })
    })
  },

  async refresh() {
    if (!app.globalData.token) return
    const request = {}
    this.noticeRequest = request
    this.setData({ loading: true, error: false, loadingMore: false })
    try {
      const data = await api.get('/messages', { type: this.data.type })
      if (this.noticeRequest !== request) return
      this.setData({
        list: (data.list || []).map(formatNotice),
        cursor: data.nextCursor || '',
        hasMore: !!data.hasMore,
        loading: false
      })
    } catch (err) {
      if (this.noticeRequest !== request) return
      this.setData({ loading: false, error: true })
    }
  },

  onType(e) {
    const type = e.currentTarget.dataset.type
    if (type === this.data.type) return
    this.setData({ type })
    this.refresh()
  },

  async onItem(e) {
    const { id } = e.currentTarget.dataset
    const target = this.data.list.find(item => String(item.id) === String(id))
    if (!target) return
    const url = target.resolvedUrl
    if (!target.isRead) {
      try {
        await api.post(`/messages/${id}/read`)
        this.setData({
          list: this.data.list.map(item => String(item.id) === String(id) ? { ...item, isRead: true } : item),
          unreadCount: Math.max(0, this.data.unreadCount - 1)
        })
        this.loadUnread()
      } catch (err) {
        wx.showToast({ title: err.message || '操作失败', icon: 'none' })
        return
      }
    }
    if (url) wx.navigateTo({ url, fail: () => this.refresh() })
  },

  async onReadAll() {
    if (this.data.markingAll) return
    this.setData({ markingAll: true })
    try {
      await api.post('/messages/read-all', { type: this.data.type || undefined })
      this.loadUnread()
      this.refresh()
      wx.showToast({ title: '已标为已读', icon: 'none' })
    } catch (err) {
      wx.showToast({ title: err.message || '操作失败', icon: 'none' })
    } finally {
      this.setData({ markingAll: false })
    }
  },

  async onReachBottom() {
    if (!app.globalData.token || !this.data.hasMore || this.data.loading || this.data.loadingMore) return
    const request = this.noticeRequest
    this.setData({ loadingMore: true })
    try {
      const data = await api.get('/messages', { type: this.data.type, cursor: this.data.cursor })
      if (this.noticeRequest !== request) return
      this.setData({
        list: this.data.list.concat((data.list || []).map(formatNotice)),
        cursor: data.nextCursor || '',
        hasMore: !!data.hasMore
      })
    } catch (err) {
      if (this.noticeRequest === request) wx.showToast({ title: '加载更多通知失败', icon: 'none' })
    } finally {
      if (this.noticeRequest === request) this.setData({ loadingMore: false })
    }
  }
})
