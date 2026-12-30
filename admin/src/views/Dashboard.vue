<script setup>
// AD34 总览 + AD35 趋势（ECharts 折线）：纯信息撮合模式的商品/求购/用户/消息四维指标
import { ref, nextTick, onMounted, onUnmounted } from 'vue'
import * as echarts from 'echarts'
import { get } from '../api'
import { showErr } from '../err'

const ov = ref(null)
const loadError = ref('')
const trendRange = ref(7)
const trendMetric = ref('product')
const chartEl = ref(null)
let chart = null

const METRIC_META = {
  product: { name: '新增商品', yAxisName: '商品数（件）' },
  wanted: { name: '新增求购', yAxisName: '求购数（条）' },
  user: { name: '新增用户', yAxisName: '用户数（人）' }
}

function onResize() {
  chart?.resize()
}

async function loadOverview() {
  loadError.value = ''
  try {
    ov.value = await get('/mk/api/admin/dashboard/overview')
  } catch (e) {
    loadError.value = e?.msg || e?.message || '工作台数据加载失败'
    showErr(e)
    throw e
  }
}

async function loadTrend() {
  try {
    const data = await get(`/mk/api/admin/dashboard/trend?metric=${trendMetric.value}&range=${trendRange.value}`)
    const list = data.list || []
    const dates = list.map(x => x.date)
    const counts = list.map(x => Number(x.count))
    const meta = METRIC_META[trendMetric.value] || { name: '新增', yAxisName: '数量' }
    const option = {
      tooltip: { trigger: 'axis' },
      legend: { data: [meta.name] },
      grid: { left: 56, right: 32, top: 36, bottom: 28 },
      xAxis: { type: 'category', data: dates },
      yAxis: { type: 'value', name: meta.yAxisName },
      series: [{
        name: meta.name,
        type: 'line',
        smooth: true,
        data: counts,
        areaStyle: { opacity: 0.12 }
      }]
    }
    await nextTick()
    if (!chartEl.value) return
    if (!chart) chart = echarts.init(chartEl.value)
    chart.setOption(option, true)
  } catch (e) {
    showErr(e)
  }
}

async function loadAll() {
  try {
    await loadOverview()
  } catch {
    return
  }
  await loadTrend()
}

function onMetricChange() {
  loadTrend()
}

onMounted(() => {
  loadAll()
  window.addEventListener('resize', onResize)
})

onUnmounted(() => {
  window.removeEventListener('resize', onResize)
  chart?.dispose()
  chart = null
})
</script>

<template>
  <div>
    <el-alert v-if="loadError" :title="loadError" type="error" show-icon :closable="false" style="margin-bottom:16px">
      <template #default>
        <el-button link type="primary" @click="loadAll">重试</el-button>
      </template>
    </el-alert>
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
        <div ref="chartEl" id="trend-chart" style="height:300px"></div>
      </div>
    </template>
  </div>
</template>
