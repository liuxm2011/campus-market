const { api, requireLogin, consumeAfterLogin, isLoggedIn, imgUrl } = require('../../utils/request')
const fmt = require('../../utils/fmt')
const { composeShareImage } = require('../../utils/share-card')
const app = getApp()

/** 审核合规：暂下线站内一对一私信 UI（避免触发社交-陌生人交友类目要求），统一通过「查看联系方式」沟通 */
const PRIVATE_MSG_ENABLED = false

/** 成色枚举名 → 中文（ProductEnums.Cond；首页/收藏页同口径） */
const COND_TEXT = { NEW: '全新', LIKE_NEW: '几乎全新', LIGHT_USED: '轻微使用', HEAVY_USED: '明显使用' }

Page({
  data: {
    id: null,
    p: null,
    similar: [],         // 相似闲置
    sellerMetaText: '',  // 卖家副信息：学院 · 楼栋（缺段省略）
    loading: true,
    error: false,
    current: 0,
    galleryH: 0,         // 画廊高度（rpx），0 = 用默认 510；由首图宽高比算出
    similarLoading: false,
    favPop: false,
    // 登录引导弹窗（记录触发来源：contact/favorite/message）
    showLoginModal: false,
    demoMode: false,
    loginFrom: '',
    // 联系方式弹窗：文本支持长按选中，剪贴板受限时仍能手动复制
    showContact: false,
    contactRows: [],
    // 举报确认弹窗
    showReportModal: false,
    // 私密留言：商品详情内嵌线程弹层（仅买家卖家双方可见）
    showMsgSheet: false,
    msgView: 'thread',     // sessions=会话列表（卖家多买家）/ thread=单人线程
    msgSessions: [],
    msgPeerId: '',
    msgPeerNick: '',
    msgList: [],
    msgUnread: 0,
    msgInput: '',
    msgSending: false,
    msgKbH: 0,
    msgSheetH: 0,
    winH: 0,
    // 消息中心跳入定位：targetPath 带 msg=消息id，onShow 自动开弹层并滚动到该条
    msgFocusId: '',
    msFocusView: ''
  },

  onLoad(options = {}) {
    const patch = {
      id: options.id,
      demoMode: app.globalData.demoMode === true
    }
    if (options.msg) {
      patch.msgFocusId = String(options.msg)
    }
    this.setData(patch)
  },

  onShow() {
    this.load({ silent: !!this.data.p })
    const action = consumeAfterLogin()
    if (action && isLoggedIn()) this.resumeAfterLogin(action)
    if (PRIVATE_MSG_ENABLED && this.data.msgFocusId) {
      const focusId = this.data.msgFocusId
      this.setData({ msgFocusId: '' })
      this.onOpenMessages(focusId)
      return
    }
    if (PRIVATE_MSG_ENABLED && this.data.showMsgSheet && this.data.msgView === 'thread' && this.data.msgPeerId) {
      this.pollMessages()
      this.startMsgPolling()
    }
  },

  resumeAfterLogin(action) {
    if (action === 'contact') this.onContactSeller()
    else if (action === 'favorite') this.toggleFavorite()
    else if (action === 'message' && PRIVATE_MSG_ENABLED) this.onOpenMessages()
  },

  load(opts) {
    const silent = !!(opts && opts.silent)
    if (!silent) {
      this.setData({ loading: true, error: false })
    }
    return api.get(`/products/${this.data.id}`).then(p => {
      const items = p.images || []
      const images = items.map(i => imgUrl((i && i.url) || i))
      const first = items[0] || {}
      let galleryH = 0
      if (first.width > 0 && first.height > 0) {
        const ratio = first.height / first.width
        galleryH = Math.round(Math.min(Math.max(678 * ratio, 480), 853))
      }
      const now = Date.now()
      const isNew = p.publishedAt && (now - new Date(String(p.publishedAt).replace(' ', 'T')).getTime() < 24 * 3600 * 1000)
      const seller = p.seller || null
      const sellerAvatar = seller && seller.avatar ? imgUrl(seller.avatar) : ''
      const sellerMetaText = seller
        ? [seller.schoolName || p.schoolName, seller.campus, seller.college, seller.building]
          .filter((v, idx, arr) => v && arr.indexOf(v) === idx)
          .join(' · ')
        : ''
      const nextCurrent = silent
        ? (this.data.current < images.length ? this.data.current : 0)
        : 0
      this.setData({
        galleryH,
        current: nextCurrent,
        isNew,
        sellerMetaText,
        p: {
          ...p,
          images,
          sellerAvatar,
          priceText: fmt.money2(p.price),
          origPriceText: p.origPrice ? fmt.money2(p.origPrice) : '',
          publishedText: fmt.timeHuman(p.publishedAt),
          isFavorite: !!p.isFavorite,
          isOwner: !!p.isOwner
        },
        loading: false,
        error: false
      })
      this.loadSimilar(p.categoryId)
      if (PRIVATE_MSG_ENABLED && isLoggedIn()) {
        this.loadUnreadCount()
      }
    }).catch(e => {
      if (!silent || !this.data.p) {
        this.setData({ loading: false, error: true })
        wx.showToast({ title: e.message || '加载失败', icon: 'none' })
      }
    })
  },

  loadUnreadCount() {
    api.get(`/products/${this.data.id}/messages/sessions`)
      .then(d => {
        const sessions = d.list || []
        this.setData({
          msgUnread: sessions.reduce((a, s) => a + (s.unread || 0), 0)
        })
      })
      .catch(() => {})
  },

  /** 相似物品：同分类取一批，去掉自己（加载态给骨架，失败静默隐藏区块） */
  loadSimilar(categoryId) {
    if (!categoryId) return
    this.setData({ similarLoading: true })
    api.get('/products', { categoryId, limit: 8 })
      .then(d => {
        const list = (d.list || [])
          .filter(x => String(x.id) !== String(this.data.id))
          .slice(0, 6)
          .map(x => ({
            ...x,
            cover: imgUrl(x.cover),
            priceText: fmt.money2(x.price),
            condText: COND_TEXT[x.condLevel] || ''
          }))
        this.setData({ similar: list, similarLoading: false })
      })
      .catch(() => this.setData({ similarLoading: false }))
  },

  onSwiper(e) {
    this.setData({ current: e.detail.current })
  },

  preview(e) {
    const idx = e.currentTarget.dataset.idx
    const urls = this.data.p.images
    wx.previewImage({ current: urls[idx], urls })
  },

  async onFavorite() {
    if (!this.data.demoMode) {
      if (!isLoggedIn()) {
        this.setData({ showLoginModal: true, loginFrom: 'favorite' })
        return
      }
      if (!(await requireLogin('favorite'))) return
    }
    this.toggleFavorite()
  },

  async toggleFavorite() {
    const wasFav = this.data.p.isFavorite
    try {
      if (wasFav) {
        await api.del(`/products/${this.data.id}/favorite`)
      } else {
        await api.post(`/products/${this.data.id}/favorite`)
      }
      this.setData({
        'p.isFavorite': !wasFav,
        'p.favoriteCount': Math.max(0, (this.data.p.favoriteCount || 0) + (wasFav ? -1 : 1)),
        favPop: !wasFav
      })
      if (!wasFav) {
        setTimeout(() => this.setData({ favPop: false }), 600)
      }
      wx.showToast({ title: wasFav ? '已取消收藏' : '已收藏', icon: 'none' })
    } catch (e) {
      wx.showToast({ title: e.message || '操作失败', icon: 'none' })
    }
  },

  /** 转发商品详情：同步返回原封面兜底，品牌分享卡通过 promise 异步覆盖 */
  onShareAppMessage() {
    const p = this.data.p
    const cover = (p && p.images && p.images[0]) || ''
    return {
      title: p ? `${p.title} ¥${p.priceText}` : '小短弓',
      path: `/pages/product-detail/index?id=${this.data.id}`,
      imageUrl: cover,
      promise: composeShareImage(cover).then(u => ({ imageUrl: u }))
    }
  },

  /** 查看联系方式（API-P05，唯一能拿到联系方式的接口） */
  async onContactSeller() {
    if (this.data.p && this.data.p.contactBlockedReason) return
    if (this._contactPending) return
    if (!this.data.demoMode) {
      if (!isLoggedIn()) {
        this.setData({ showLoginModal: true, loginFrom: 'contact' })
        return
      }
      if (!(await requireLogin('contact'))) return
    }
    this._contactPending = true
    try {
      const c = await api.get(`/products/${this.data.id}/contact`)
      const rows = []
      if (c.phone) rows.push({ label: '手机号', value: c.phone })
      if (c.wechat) rows.push({ label: '微信', value: c.wechat })
      if (c.qq) rows.push({ label: 'QQ', value: c.qq })
      if (!rows.length) {
        wx.showToast({ title: '发布者未留联系方式', icon: 'none' })
        return
      }
      this.setData({ showContact: true, contactRows: rows })
    } catch (e) {
      wx.showToast({ title: e.message || '获取联系方式失败', icon: 'none' })
    } finally {
      this._contactPending = false
    }
  },

  closeContact() {
    this.setData({ showContact: false })
  },

  onCopyContact() {
    const text = this.data.contactRows.map(r => `${r.label}：${r.value}`).join('\n')
    wx.setClipboardData({
      data: text,
      fail: () => wx.showToast({ title: '复制受限，请长按文字复制', icon: 'none' })
    })
  },

  /* ---------------- 私密留言（v1.5 / v1.6 分组会话 + v1.9 3s 增量轮询） ---------------- */

  async onOpenMessages(e) {
    const focusMsgId = typeof e === 'string'
      ? e
      : ((e && e.currentTarget && e.currentTarget.dataset && e.currentTarget.dataset.focusMsgId) || null)
    if (this.data.p && this.data.p.contactBlockedReason) return
    if (!this.data.demoMode) {
      if (!isLoggedIn()) {
        this.setData({ showLoginModal: true, loginFrom: 'message' })
        return
      }
      if (!(await requireLogin('message'))) return
    }
    if (!this.data.winH) {
      this.setData({ winH: wx.getSystemInfoSync().windowHeight })
    }
    this.setData({ showMsgSheet: true })
    this.loadSessions(focusMsgId)
  },

  loadSessions(focusMsgId) {
    if (!this.data.p) {
      return this.load().then(() => {
        if (!this.data.p) return
        this.loadSessions(focusMsgId)
      })
    }
    api.get(`/products/${this.data.id}/messages/sessions`, { focusMsgId: focusMsgId || undefined })
      .then(d => {
        const sessions = (d.list || []).map(s => ({
          ...s,
          peerAvatar: s.peerAvatar ? imgUrl(s.peerAvatar) : '',
          timeText: s.lastTime ? fmt.timeHuman(s.lastTime) : ''
        }))
        this.setData({
          msgSessions: sessions,
          msgUnread: sessions.reduce((a, s) => a + (s.unread || 0), 0)
        })
        const focusPeer = d.focusPeerId ? String(d.focusPeerId) : ''
        const p = this.data.p || {}
        if (sessions.length === 1 && !focusPeer) {
          this.openSession(String(sessions[0].peerId), sessions[0].peerNick, focusMsgId)
        } else if (focusPeer) {
          this.openSession(focusPeer, this.peerNickOf(focusPeer, sessions), focusMsgId)
        } else if (!p.isOwner && p.seller && p.seller.id) {
          this.openSession(p.seller.id, p.seller.nickname || '发布者', focusMsgId)
        } else {
          this.setData({ msgView: 'sessions' })
        }
      })
      .catch(e => wx.showToast({ title: e.message || '留言加载失败', icon: 'none' }))
  },

  peerNickOf(peerId, sessions) {
    const s = (sessions || this.data.msgSessions).find(x => String(x.peerId) === String(peerId))
    return s ? s.peerNick : ((this.data.p || {}).isOwner ? '买家' : '发布者')
  },

  onOpenSession(e) {
    const peer = e.currentTarget.dataset.peer
    const nick = e.currentTarget.dataset.nick
    if (peer) this.openSession(String(peer), nick)
  },

  openSession(peerId, peerNick, focusMsgId) {
    this.setData({ msgView: 'thread', msgPeerId: peerId, msgPeerNick: peerNick || '', msFocusView: '' })
    this.loadMessages(focusMsgId)
    this.startMsgPolling()
  },

  backToSessions() {
    this.stopMsgPolling()
    this.setData({ msgView: 'sessions' })
    this.loadSessions()
  },

  loadMessages(focusMsgId, afterId) {
    const peerId = this.data.msgPeerId
    if (!peerId) return
    api.get(`/products/${this.data.id}/messages`, { peerId, afterId })
      .then(d => {
        const fresh = (d.list || []).map(item => this.decorateMsg(item))
        if (afterId) {
          if (!fresh.length) return
          this.setData({ msgList: this.data.msgList.concat(fresh) })
          const unreadItems = fresh.filter(x => !x.isMine && !x.isRead)
          if (unreadItems.length) {
            unreadItems.forEach(x => api.post(`/messages/${x.id}/read`).catch(() => {}))
            this.markSessionRead()
          }
          return
        }
        const patch = { msgList: fresh }
        const focus = focusMsgId || this.data.msgFocusId
        if (focus && fresh.some(x => String(x.id) === String(focus))) {
          patch.msFocusView = 'ms-' + focus
        }
        this.setData(patch)
        const unreadItems = fresh.filter(x => !x.isMine && !x.isRead)
        if (unreadItems.length) {
          unreadItems.forEach(x => api.post(`/messages/${x.id}/read`).catch(() => {}))
          this.markSessionRead()
        }
      })
      .catch(e => {
        if (!afterId) wx.showToast({ title: e.message || '留言加载失败', icon: 'none' })
      })
  },

  startMsgPolling() {
    this.stopMsgPolling()
    this._msgTimer = setInterval(() => this.pollMessages(), 3000)
  },

  stopMsgPolling() {
    if (this._msgTimer) {
      clearInterval(this._msgTimer)
      this._msgTimer = null
    }
  },

  pollMessages() {
    const peerId = this.data.msgPeerId
    if (!peerId || !this.data.showMsgSheet || this.data.msgView !== 'thread') return
    const list = this.data.msgList
    const afterId = list.length ? list[list.length - 1].id : undefined
    this.loadMessages(null, afterId)
  },

  markSessionRead() {
    const peerId = this.data.msgPeerId
    if (!peerId) return
    const sessions = this.data.msgSessions.map(s =>
      String(s.peerId) === String(peerId) ? { ...s, unread: 0 } : s)
    this.setData({
      msgSessions: sessions,
      msgUnread: sessions.reduce((a, s) => a + (s.unread || 0), 0)
    })
    const tb = typeof this.getTabBar === 'function' ? this.getTabBar() : null
    if (tb && typeof tb.syncUnread === 'function') tb.syncUnread()
  },

  decorateMsg(item) {
    return {
      ...item,
      timeText: item.createdAt ? fmt.timeHuman(item.createdAt) : ''
    }
  },

  closeMsgSheet() {
    this.stopMsgPolling()
    this.unlistenKeyboard()
    this.setData({ showMsgSheet: false, msgKbH: 0, msgSheetH: 0, msgView: 'sessions', msgPeerId: '', msgPeerNick: '' })
  },

  onMsgInput(e) {
    this.setData({ msgInput: e.detail.value })
  },

  onKbChange(e) {
    const h = (e && (e.detail ? e.detail.height : e.height)) || 0
    const winH = this.data.winH || wx.getSystemInfoSync().windowHeight
    this.setData({
      msgKbH: h,
      msgSheetH: h > 0 ? Math.max(winH - h, 0) : 0
    })
  },

  onInputFocus() {
    if (this._kbLis) return
    this._kbLis = res => this.onKbChange(res)
    wx.onKeyboardHeightChange(this._kbLis)
  },

  onInputBlur() {
    this.unlistenKeyboard()
    setTimeout(() => {
      if (!this.data.showMsgSheet) return
      this.setData({ msgKbH: 0, msgSheetH: 0 })
    }, 250)
  },

  unlistenKeyboard() {
    if (this._kbLis) {
      wx.offKeyboardHeightChange(this._kbLis)
      this._kbLis = null
    }
  },

  onHide() {
    this.stopMsgPolling()
    this.unlistenKeyboard()
  },

  onUnload() {
    this.stopMsgPolling()
    this.unlistenKeyboard()
  },

  async onSendMsg() {
    const content = (this.data.msgInput || '').trim()
    if (!content) {
      wx.showToast({ title: '请输入留言内容', icon: 'none' })
      return
    }
    if (this.data.msgSending) return
    this.setData({ msgSending: true })
    try {
      if (this.data.p.isOwner) {
        const target = [...this.data.msgList].reverse().find(x => !x.isMine)
        if (!target) {
          this.setData({ msgSending: false })
          wx.showToast({ title: '暂无买家留言可回复', icon: 'none' })
          return
        }
        await api.post(`/messages/${target.id}/reply`, { content })
      } else {
        await api.post(`/products/${this.data.id}/messages`, { content })
      }
      this.setData({ msgInput: '' })
      this.loadMessages()
      wx.showToast({ title: '已发送', icon: 'none' })
    } catch (e) {
      wx.showToast({ title: e.message || '发送失败', icon: 'none' })
    } finally {
      this.setData({ msgSending: false })
    }
  },

  goHome() {
    wx.switchTab({ url: '/pages/home/index' })
  },

  onReport() {
    if (app.globalData.demoMode) {
      wx.showToast({ title: '演示模式不会联系真实客服', icon: 'none' })
      return
    }
    this.setData({ showReportModal: true })
  },

  closeReportModal() {
    this.setData({ showReportModal: false })
  },

  goCategory() {
    const categoryId = (this.data.p && this.data.p.categoryId) || ''
    wx.navigateTo({ url: `/pages/search/index?browse=1&categoryId=${encodeURIComponent(categoryId)}` })
  },

  /* ---------------- 登录引导弹窗 ---------------- */

  goLoginFromModal() {
    const from = this.data.loginFrom
    const action = from === 'contact' ? 'contact' : (from === 'message' ? 'message' : 'favorite')
    this.setData({ showLoginModal: false })
    requireLogin(action).then(ok => {
      if (ok === true) this.resumeAfterLogin(action)
    })
  },

  closeLoginModal() {
    this.setData({ showLoginModal: false })
  },

  onManage() {
    wx.navigateTo({ url: '/pages/my-listings/index' })
  },

  goSimilar(e) {
    const id = e.currentTarget.dataset.id
    const url = `/pages/product-detail/index?id=${id}`
    if (getCurrentPages().length >= 10) {
      wx.redirectTo({ url })
    } else {
      wx.navigateTo({ url })
    }
  }
})
