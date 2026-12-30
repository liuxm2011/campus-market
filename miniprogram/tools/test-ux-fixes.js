const assert = require('node:assert/strict')
const test = require('node:test')

const appPath = require.resolve('../app')
const requestPath = require.resolve('../utils/request')

function boot({ token = 'tk-1', explicit = true, school = { id: 1, name: '北京大学' }, respond = () => ({}) } = {}) {
  for (const key of Object.keys(require.cache)) {
    if (key.includes('/miniprogram/')) delete require.cache[key]
  }
  const storage = new Map()
  if (token) storage.set('mk_token', token)
  if (explicit) storage.set('mk_logged_explicit', '1')
  if (school) storage.set('mk_school', school)

  const log = { navigateTo: [], switchTab: [], modals: [], toasts: [], requests: [] }
  let app = null
  let modalConfirm = true

  global.wx = {
    getDeviceInfo: () => ({ platform: 'devtools' }),
    getAccountInfoSync: () => ({ miniProgram: { envVersion: 'develop' } }),
    getStorageSync: k => (storage.has(k) ? storage.get(k) : ''),
    setStorageSync: (k, v) => storage.set(k, v),
    removeStorageSync: k => storage.delete(k),
    navigateTo: o => log.navigateTo.push(o.url),
    switchTab: o => log.switchTab.push(o.url),
    navigateBack: () => {},
    showToast: o => log.toasts.push(o.title),
    showModal: o => {
      log.modals.push(o)
      if (o.success) o.success({ confirm: modalConfirm, cancel: !modalConfirm })
    },
    request: o => {
      const url = new URL(o.url)
      const path = url.pathname.replace('/mk/api', '')
      log.requests.push({ method: o.method, path, params: Object.fromEntries(url.searchParams), data: o.data })
      const res = respond(o.method, path, url.searchParams, o.data)
      if (res && res.__fail) {
        o.fail(new Error('network'))
        return
      }
      o.success({ statusCode: 200, data: { code: 0, data: res || {} } })
    }
  }
  global.App = cfg => { app = cfg }
  global.getApp = () => app
  global.getCurrentPages = () => [{ route: 'pages/home/index' }]
  require(appPath)
  app.onLaunch({})
  if (token) app.globalData.token = token
  if (school) app.globalData.school = school
  require(requestPath)

  return {
    app,
    log,
    setModalConfirm: v => { modalConfirm = v }
  }
}

function loadPage(relPath, tabBar = null) {
  let def = null
  global.Page = cfg => { def = cfg }
  const full = require.resolve(relPath)
  delete require.cache[full]
  require(full)
  const inst = Object.create(def)
  inst.data = JSON.parse(JSON.stringify(def.data))
  inst.setData = function (patch) {
    for (const [k, v] of Object.entries(patch)) {
      if (k.includes('.')) {
        const [a, b] = k.split('.')
        this.data[a] = { ...(this.data[a] || {}), [b]: v }
      } else {
        this.data[k] = v
      }
    }
  }
  inst.getTabBar = () => tabBar
  return inst
}

const flush = () => new Promise(r => setImmediate(r))

test('product-detail: 静默刷新不闪白且不重置轮播索引，画廊按 678rpx 算高度，静默拉未读', async () => {
  const { log } = boot({
    respond: (method, path) => {
      if (path === '/products/42') {
        return {
          id: 42,
          title: '二手键盘',
          price: 120,
          categoryId: 3,
          images: [
            { url: '/mk/upload/a.jpg', width: 678, height: 678 },
            { url: '/mk/upload/b.jpg', width: 678, height: 678 }
          ],
          seller: { id: 9, nickname: '小弓同学' }
        }
      }
      if (path === '/products/42/messages/sessions') {
        return { list: [{ peerId: 2, unread: 3 }] }
      }
      return { list: [] }
    }
  })

  const p = loadPage('../pages/product-detail/index')
  p.onLoad({ id: '42' })
  p.onShow()
  await flush()
  await flush()

  assert.equal(p.data.loading, false)
  assert.equal(p.data.galleryH, 678)
  assert.equal(p.data.msgUnread, 3)

  p.setData({ current: 1 })
  let loadingSetToTrue = false
  const origSetData = p.setData.bind(p)
  p.setData = patch => {
    if (patch.loading === true) loadingSetToTrue = true
    origSetData(patch)
  }

  p.onShow()
  await flush()
  await flush()
  assert.equal(loadingSetToTrue, false)
  assert.equal(p.data.current, 1)

  p.goCategory()
  assert.equal(log.navigateTo.at(-1), '/pages/search/index?browse=1&categoryId=3')
  p.goHome()
  assert.equal(log.switchTab.at(-1), '/pages/home/index')
})

test('alert-settings: 游客进入呈现页内游客态，不自动跳转登录形成死循环', async () => {
  const { log } = boot({ token: '', explicit: false })
  const p = loadPage('../pages/alert-settings/index')
  p.onShow()
  await flush()

  assert.equal(p.data.guest, true)
  assert.equal(p.data.loading, false)
  assert.deepEqual(log.navigateTo, [])
  assert.deepEqual(log.requests, [])
})

test('alert-settings: 空关键词提示并拦截，移除提醒需二次确认', async () => {
  const { log, setModalConfirm } = boot({
    respond: (method, path) => {
      if (path === '/subscriptions') return { settings: { enabled: 1 }, keywords: [{ id: 7, keyword: '吉他' }], categories: [], limits: {} }
      return {}
    }
  })
  const p = loadPage('../pages/alert-settings/index')
  p.setData({ newKeyword: '   ' })
  await p.onAddKeyword()
  assert.ok(log.toasts.includes('请输入关键词'))
  assert.equal(log.requests.filter(r => r.method === 'POST').length, 0)

  setModalConfirm(false)
  p.onRemove({ currentTarget: { dataset: { id: 7, label: '吉他' } } })
  await flush()
  assert.equal(log.modals.length, 1)
  assert.equal(log.requests.filter(r => r.method === 'DELETE').length, 0)

  setModalConfirm(true)
  p.onRemove({ currentTarget: { dataset: { id: 7, label: '吉他' } } })
  await flush()
  assert.equal(log.requests.filter(r => r.method === 'DELETE').length, 1)
})

test('school-select: 老用户从 profile 切校默认同意协议并标记当前学校', () => {
  boot({ school: { id: 5, name: '复旦大学' } })
  const p = loadPage('../pages/school-select/index')
  p.onLoad({ from: 'profile' })

  assert.equal(p.data.agreed, true)
  assert.equal(String(p.data.currentSchoolId), '5')
})

test('search: 清空按钮回到发现态，筛选计数与重置生效', async () => {
  boot({ respond: () => ({ list: [], total: 0, hasMore: false }) })
  const p = loadPage('../pages/search/index')
  p.onLoad({ kw: '显示器' })
  await flush()
  assert.equal(p.data.searched, true)

  p.selectSort({ detail: { value: '1' } })
  p.selectCondition({ detail: { value: '1' } })
  assert.equal(p.data.activeFilterCount, 2)

  p.resetFilters()
  assert.equal(p.data.sortIndex, 0)
  assert.equal(p.data.conditionIndex, 0)
  assert.equal(p.data.activeFilterCount, 0)

  p.onClearKw()
  assert.equal(p.data.kw, '')
  assert.equal(p.data.searched, false)
})

test('messages: 过滤白名单外假链接，已读消息点击不再重复发 read', async () => {
  const { log } = boot({
    respond: (method, path) => {
      if (path === '/messages/unread-count') return { total: 1 }
      if (path === '/messages') {
        return {
          list: [
            { id: 1, type: 'SYSTEM', title: '旧订单', targetPath: '/pages/order-detail/index?id=1', isRead: true },
            { id: 2, type: 'ALERT', title: '降价提醒', targetPath: '/pages/product-detail/index?id=9', isRead: true }
          ],
          hasMore: false
        }
      }
      return {}
    }
  })

  const p = loadPage('../pages/messages/index')
  p.onShow()
  await flush()
  await flush()

  assert.equal(p.data.unreadCount, 1)
  assert.equal(p.data.list[0].resolvedUrl, '')
  assert.equal(p.data.list[1].resolvedUrl, '/pages/product-detail/index?id=9')

  await p.onItem({ currentTarget: { dataset: { id: 2 } } })
  assert.equal(log.requests.filter(r => r.path === '/messages/2/read').length, 0)
  assert.equal(log.navigateTo.at(-1), '/pages/product-detail/index?id=9')
})

test('home/profile/my-listings: 通知走 navigateTo，首页翻页返回保留列表，我的发布点卡片进详情', async () => {
  const { log } = boot({
    respond: (method, path) => {
      if (path === '/products') return { list: [{ id: 1, title: '书', price: 10 }], nextCursor: 'c2', hasMore: true }
      if (path === '/user/me' || path === '/user/overview') return { __fail: true }
      return {}
    }
  })

  let selectedTab = -1
  const fakeTabBar = {
    setData: patch => { if ('selected' in patch) selectedTab = patch.selected },
    syncUnread: () => Promise.resolve(4)
  }

  const profile = loadPage('../pages/profile/index', fakeTabBar)
  profile.onShow()
  await flush()
  await flush()
  assert.equal(selectedTab, 3)
  assert.equal(profile.data.unread, 4)
  assert.equal(profile.data.loadError, true)
  profile.goNotices()
  assert.equal(log.navigateTo.at(-1), '/pages/messages/index')

  const home = loadPage('../pages/home/index', fakeTabBar)
  home.onShow()
  await flush()
  home._loadedPages = 2
  const reqCountBefore = log.requests.filter(r => r.path === '/products').length
  home.onShow()
  await flush()
  assert.equal(log.requests.filter(r => r.path === '/products').length, reqCountBefore)
  home.goAllCategory()
  assert.equal(log.navigateTo.at(-1), '/pages/search/index?browse=1')
  home.goMessages()
  assert.equal(log.navigateTo.at(-1), '/pages/messages/index')

  const listings = loadPage('../pages/my-listings/index')
  listings.onProductDetail({ currentTarget: { dataset: { id: 88 } } })
  assert.equal(log.navigateTo.at(-1), '/pages/product-detail/index?id=88')
})
