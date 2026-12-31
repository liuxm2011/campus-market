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
    redirectTo: o => log.navigateTo.push(o.url),
    switchTab: o => log.switchTab.push(o.url),
    navigateBack: () => {},
    showLoading: () => {},
    hideLoading: () => {},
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

test('publish V1: 首图自动 AI 识别预填并缓存上传，面议提交 0 元无需描述与约见地点', async () => {
  const { log } = boot({
    respond: (method, path) => {
      if (path === '/categories') return [{ id: 2, name: '教材' }, { id: 9, name: '其他' }]
      if (path === '/user/me') return { hasPhone: true, wechat: 'wx_stu' }
      if (path === '/ai/publish-suggest') {
        return {
          title: '同济高数第七版',
          description: '书页整洁无缺页',
          categoryId: 2,
          categoryName: '教材',
          condLevel: 'LIKE_NEW',
          priceMin: 12,
          priceMax: 20,
          riskLevel: 'SAFE',
          recognized: true,
          source: 'AI'
        }
      }
      if (path === '/products' && method === 'POST') return { id: '101' }
      return {}
    }
  })

  let uploadCalls = 0
  global.wx.uploadFile = o => {
    uploadCalls++
    o.success({ data: JSON.stringify({ code: 0, data: { url: '/mk/upload/first.jpg' } }) })
  }
  global.wx.chooseMedia = o => o.success({ tempFiles: [{ tempFilePath: 'wxfile://tmp_1.jpg' }] })
  const origSetTimeout = global.setTimeout
  global.setTimeout = fn => { fn(); return 0 }
  try {
    const p = loadPage('../pages/publish/index')
    p.onLoad({})
    await flush()
    p.openProductForm()
    p.choose()
    await flush()
    await flush()

    assert.equal(uploadCalls, 1)
    assert.equal(p.data.title, '同济高数第七版')
    assert.equal(p.data.catIndex, 0)
    assert.deepEqual(p.data.aiPriceHints, [12, 20])

    p.onToggleNegotiable()
    p.setData({ description: '', meetPlace: '' })
    await p.submit()

    assert.equal(uploadCalls, 1)
    const postReq = log.requests.find(r => r.method === 'POST' && r.path === '/products')
    assert.ok(postReq)
    assert.equal(postReq.data.price, 0)
    assert.equal(postReq.data.description, '')
    assert.equal(postReq.data.meetPlace, '')
  } finally {
    global.setTimeout = origSetTimeout
  }
})

test('publish-wanted V1: 一句话 AI 智能整理与空预算面议直接发布', async () => {
  const { log } = boot({
    respond: (method, path) => {
      if (path === '/categories') return [{ id: 2, name: '教材' }, { id: 12, name: 'PPT 排版' }]
      if (path === '/user/me') return { hasPhone: true }
      if (path === '/ai/wanted-parse') {
        return {
          title: '求剪 1 分钟招新视频',
          description: '周五前交付，素材已准备好',
          categoryId: 12,
          categoryName: 'PPT 排版',
          budgetMin: null,
          budgetMax: null,
          condLevel: null,
          suggestedKind: 'skill',
          riskLevel: 'SAFE',
          source: 'AI'
        }
      }
      if (path === '/wanted' && method === 'POST') return { id: '201' }
      return {}
    }
  })

  const { formatWantedBudget } = require('../utils/wanted-category')
  assert.equal(formatWantedBudget({ budgetMin: null, budgetMax: null }), '预算面议')
  assert.equal(formatWantedBudget({ budgetMin: null, budgetMax: 0 }), '预算面议')

  const origSetTimeout = global.setTimeout
  global.setTimeout = fn => { fn(); return 0 }
  try {
    const p = loadPage('../pages/publish-wanted/index')
    p.onLoad({ kind: 'skill' })
    await flush()
    p.onRawText({ detail: { value: '周五前帮剪一条1分钟社团招新视频，素材已准备好' } })
    await p.onAiParse()

    assert.equal(p.data.kw, '求剪 1 分钟招新视频')
    assert.equal(p.data.budgetSummary, '预算面议')
    assert.equal(p.data.catIndex, 0)

    await p.submit()
    const postReq = log.requests.find(r => r.method === 'POST' && r.path === '/wanted')
    assert.ok(postReq)
    assert.equal(postReq.data.title, '求剪 1 分钟招新视频')
    assert.equal(postReq.data.budgetMax, undefined)
  } finally {
    global.setTimeout = origSetTimeout
  }
})

function setupPublishWithAi(aiReply) {
  const ctx = boot({
    respond: (method, path) => {
      if (path === '/categories') return [{ id: 2, name: '教材' }, { id: 9, name: '其他' }]
      if (path === '/user/me') return { hasPhone: true }
      if (path === '/ai/publish-suggest') return aiReply()
      return {}
    }
  })
  global.wx.uploadFile = o => o.success({ data: JSON.stringify({ code: 0, data: { url: '/mk/upload/shot.jpg' } }) })
  global.wx.chooseMedia = o => o.success({ tempFiles: [{ tempFilePath: 'wxfile://shot.jpg' }] })
  const page = loadPage('../pages/publish/index')
  page.onLoad({})
  return { ...ctx, page }
}

test('publish V1: 截图等非商品图提示无法识别，不预填，已有 AI 预填内容被清掉，手填内容保留', async () => {
  const itemReply = {
    title: '黑色头戴式耳机', description: '外观完好', categoryId: 2, categoryName: '教材',
    condLevel: 'LIKE_NEW', priceMin: 50, priceMax: 150, riskLevel: 'SAFE', recognized: true, source: 'AI'
  }
  const notItemReply = {
    title: null, description: null, categoryId: null, categoryName: null, condLevel: null,
    priceMin: null, priceMax: null, riskLevel: 'SAFE', recognized: false, source: 'AI',
    fallbackReason: '图片不是可转让的商品实物'
  }
  let reply = notItemReply
  const { page, log } = setupPublishWithAi(() => reply)
  await flush()
  page.openProductForm()

  page.choose()
  await flush()
  await flush()
  assert.equal(page.data.title, '')
  assert.equal(page.data.catIndex, -1)
  assert.deepEqual(page.data.aiPriceHints, [])
  assert.match(page.data.aiNoticeText, /不是商品实物/)
  assert.ok(log.toasts.includes('无法识别图片，请手动填写'))

  reply = itemReply
  await page.runAiSuggest({ auto: false })
  assert.equal(page.data.title, '黑色头戴式耳机')
  assert.equal(page.data.aiNoticeText, '')

  reply = notItemReply
  await page.runAiSuggest({ auto: false })
  assert.equal(page.data.title, '', 'AI 预填的标题要随着识别失败被清掉，避免留下误导内容')
  assert.match(page.data.aiNoticeText, /不是商品实物/)

  page.onTitle({ detail: { value: '我自己写的标题' } })
  await page.runAiSuggest({ auto: false })
  assert.equal(page.data.title, '我自己写的标题', '用户手填内容不能被清掉')
})

test('publish V1: AI 服务不可用或超额时提示无法识别，保留手填，不阻断发布', async () => {
  let fail = true
  const { page } = setupPublishWithAi(() => (fail ? { __fail: true } : {}))
  await flush()
  page.openProductForm()
  page.onTitle({ detail: { value: '手写标题' } })

  page.choose()
  await flush()
  await flush()
  assert.match(page.data.aiNoticeText, /暂时无法识别/)
  assert.equal(page.data.title, '手写标题')
  assert.equal(page.data.aiSuggesting, false)
})
