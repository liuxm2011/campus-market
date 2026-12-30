/**
 * 页面路由 SSOT（纯信息撮合模式）。
 *
 * 商品/求购详情等跨页跳转路径**只允许在这一处定义**，页面禁止直写；
 * 新增业务类型只改这个文件。
 */
const ROUTES = {
  // 商品详情
  product: '/pages/product-detail/index',
  // 求购详情
  wanted: '/pages/wanted-detail/index'
}

module.exports = { ROUTES }
