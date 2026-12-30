/**
 * 品牌分享卡片（2026-11-17）
 *
 * 把标语「拉满小短弓，亮出你的本事」烧进商品转发封面图底部，
 * 让每一次商品分享都自带品牌露出。
 *
 * 实现：离屏 canvas（wx.createOffscreenCanvas({type:'2d'})，基础库 ≥2.16.1，
 * 项目 libVersion 3.7.8 满足）画「封面图 aspectFill + 底部半透明标语条 + 白色标语」，
 * 导出临时图片作 onShareAppMessage.imageUrl。
 *
 * 容错原则：任何一步失败都静默回退原封面图（无图 / 无 canvas / 图片加载失败 / 导出失败），
 * 绝不阻断转发——转发行为与改造前完全一致。
 */

const SLOGAN = '拉满小短弓，亮出你的本事'

// 分享图尺寸（微信卡片缩略图常见比例附近，字号按宽度计算，长文案换行）
const W = 520
const H = 390
const BAND_H = 64   // 底部标语条高度

// 兜底超时：图片既不 onload 也不 onerror（弱网/CDN 挂起）时 Promise 永不 resolve，
// onShareAppMessage 会一直挂住、转发面板卡死不弹。到点直接回退原封面。
const TIMEOUT_MS = 1500

/**
 * 组合品牌分享封面
 * @param {string} coverUrl 商品封面图（网络路径或本地路径；空串/无图返回空串）
 * @returns {Promise<string>} 临时图片路径；任何失败回退 coverUrl 原值
 */
function composeShareImage(coverUrl) {
  return new Promise((resolve) => {
    if (!coverUrl) return resolve('')
    // 统一出口：先清超时定时器再 resolve（多个出口都走这里，保证不留下悬挂定时器；
    // 超时后异步导出再回调到 done 只是重复 resolve，对 Promise 无副作用）
    const timer = setTimeout(() => resolve(coverUrl), TIMEOUT_MS)
    const done = (url) => {
      clearTimeout(timer)
      resolve(url)
    }
    try {
      const canvas = wx.createOffscreenCanvas({ type: '2d', width: W, height: H })
      const ctx = canvas.getContext('2d')
      const img = canvas.createImage()
      img.onload = () => {
        try {
          // 1) 封面图 aspectFill 铺满画布
          const scale = Math.max(W / img.width, H / img.height)
          const dw = img.width * scale
          const dh = img.height * scale
          ctx.drawImage(img, (W - dw) / 2, (H - dh) / 2, dw, dh)
          // 2) 底部标语条：暖黑半透明底 + 白色标语（居中）
          ctx.fillStyle = 'rgba(36, 23, 18, 0.55)'
          ctx.fillRect(0, H - BAND_H, W, BAND_H)
          ctx.fillStyle = '#FFFFFF'
          ctx.font = '500 26px sans-serif'
          ctx.textAlign = 'center'
          ctx.textBaseline = 'middle'
          ctx.fillText(SLOGAN, W / 2, H - BAND_H / 2)
          // 3) 导出临时图：OffscreenCanvas 没有 toTempFilePathSync，
          //    只能走 wx.canvasToTempFilePath（异步回调），失败同样回退原图
          wx.canvasToTempFilePath({
            canvas,
            x: 0, y: 0, width: W, height: H,
            destWidth: W, destHeight: H,
            fileType: 'jpg', quality: 0.85,
            success: r => done((r && r.tempFilePath) || coverUrl),
            fail: () => done(coverUrl)
          })
        } catch (e) {
          done(coverUrl)
        }
      }
      img.onerror = () => done(coverUrl)
      img.src = coverUrl
    } catch (e) {
      done(coverUrl)
    }
  })
}

module.exports = { composeShareImage }
