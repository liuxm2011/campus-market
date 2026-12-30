Page({
  data: {
    version: require('../../utils/config').AGREEMENT_VERSION,
    mode: 'agreement'
  },

  onLoad(options = {}) {
    const isPrivacy = options.tab === 'privacy' || (options.url || '').includes('privacy')
    const mode = isPrivacy ? 'privacy' : 'agreement'
    this.setData({ mode })
    wx.setNavigationBarTitle({ title: isPrivacy ? '隐私政策' : '用户协议' })
  },

  onSwitchMode(e) {
    const mode = e.currentTarget.dataset.mode === 'privacy' ? 'privacy' : 'agreement'
    if (mode === this.data.mode) return
    this.setData({ mode })
    wx.setNavigationBarTitle({ title: mode === 'privacy' ? '隐私政策' : '用户协议' })
  }
})
