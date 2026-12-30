<script setup>
// AD34 总览 + AD35 趋势（ECharts 折线）：纯信息撮合模式的商品/求购/用户/消息四维指标
import { ref, onMounted } from 'vue'
import * as echarts from 'echarts'
import { get } from '../api'

const ov = ref(null)
const trendRange = ref(7)
const trendMetric = ref('product')
let chart = null

const METRIC_NAME = { product: '新增商品', wanted: '新增求购', user: '新增用户' }

async function loadOverview() {
  ov.value = await get('/mk/api/admin/dashboard/overview')
}
async function loadTrend() {
  const data = await get(`/mk/api/admin/dashboard/trend?metric=${trendMetric.value}&range=${trendRange.value}`)
  const list = data.list || []
  const dates = list.map(x => x.date)
  const counts = list.map(x => Number(x.count))
  const option = {
    tooltip: { trigger: 'axis' },
    legend: { data: [METRIC_NAME[trendMetric.value] || '新增'] },
    grid: { left: 48, right: 32, top: 36, bottom: 28 },
    xAxis: { type: 'category', data: dates },
    yAxis: { type: 'value', name: '数量' },
    series: [{
      name: METRIC_NAME[trendMetric.value] || '新增',
      type: 'line',
      smooth: true,
      data: counts,
      areaStyle: { opacity: 0.12 }
    }]
  }
  if (!chart) chart = echarts.init(document.getElementById('trend-chart'))
  chart.setOption(option, true)
}
function onMetricChange() {
  loadTrend().catch(() => {})
}

onMounted(async () => {
  await loadOverview().catch(() => {})
  await loadTrend().catch(() => {})
  window.addEventListener('resize', () => chart && chart.resize())
})
</script>

<template>
  <div>
    <template v-if="ov">
      <div class="stat-grid">
        <div class="stat-card">
          <div class="label">今日新增</div>
          <div class="value red num">{{ ov.today?.newProducts }}</div>
          <div class="label">求购 {{ ov.today?.newWanted }} · 用户 {{ ov.today?.newUsers }} · 消息 {{ ov.today?.messages }}</div>
        </div>
        <div class="stat-card">
          <div class="label">近 7 日新增商品</div>
          <div class="value num">{{ ov.d7?.newProducts }}</div>
          <div class="label">求购 {{ ov.d7?.newWanted }} · 用户 {{ ov.d7?.newUsers }} · 消息 {{ ov.d7?.messages }}</div>
        </div>
        <div class="stat-card">
          <div class="label">近 30 日新增商品</div>
          <div class="value num">{{ ov.d30?.newProducts }}</div>
          <div class="label">求购 {{ ov.d30?.newWanted }} · 用户 {{ ov.d30?.newUsers }} · 消息 {{ ov.d30?.messages }}</div>
        </div>
        <div class="stat-card">
          <div class="label">在售商品</div>
          <div class="value">{{ ov.onSaleProducts }}</div>
          <div class="label">待办：已下架待审 {{ ov.todo?.pendingProducts }}</div>
        </div>
      </div>
      <div class="page-card">
        <div class="filter-bar" style="margin-bottom:4px">
          <el-radio-group v-model="trendMetric" size="small" @change="onMetricChange">
            <el-radio-button value="product">新增商品</el-radio-button>
            <el-radio-button value="wanted">新增求购</el-radio-button>
            <el-radio-button value="user">新增用户</el-radio-button>
          </el-radio-group>
          <el-select v-model="trendRange" size="small" style="width:110px" @change="onMetricChange">
            <el-option :value="7" label="近 7 天" />
            <el-option :value="30" label="近 30 天" />
            <el-option :value="90" label="近 90 天" />
          </el-select>
        </div>
        <div id="trend-chart" style="height:300px"></div>
      </div>
    </template>
  </div>
</template>
