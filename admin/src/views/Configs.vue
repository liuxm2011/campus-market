<script setup>
// AD32/AD33 参数配置：只能改既有键的值（加键走 sql/migrate）；费率键 [0,1] 前端先拦一层
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { get, put, qs } from '../api'
import { showErr } from '../err'

const loading = ref(false)
const rows = ref([])
const kw = ref('')
const dlg = ref(false)
const current = ref({ key: '', oldValue: '', value: '', remark: '', valueType: '' })

// 只有费率是比例值（[0,1]）；mk.fee.min 是金额（如 0.50 元），不在此列
const FEE_KEYS = ['mk.fee.rate']
// 发布机审追加词表：逗号/顿号/分号/换行分隔，后端会忽略少于 2 字的词
const WORDS_KEY = 'mk.product.sensitive.words'

async function load() {
  loading.value = true
  try {
    rows.value = await get('/mk/api/admin/configs' + qs({ kw: kw.value }))
  } catch (e) { showErr(e) } finally { loading.value = false }
}
function isFee(key) { return FEE_KEYS.includes(key) }
// 有效词个数（≥2 字才算，与后端 ContentGuard 口径一致）
function wordCount(value) {
  return String(value || '').split(/[，,、;；\s]+/).map(s => s.trim()).filter(s => s.length >= 2).length
}
function openEdit(row) {
  current.value = { ...row, oldValue: row.value, value: row.value }
  dlg.value = true
}
async function save() {
  const { key, value, valueType } = current.value
  // 敏感词表允许清空（空值 = 只用后端内置词表），其余键不允许为空
  if (key === WORDS_KEY) {
    const raw = String(value || '')
    if (raw.length > 2000) { ElMessage.error('词表最多 2000 字'); return }
    const bad = raw.split(/[，,、;；\s]+/).map(s => s.trim()).filter(s => s && s.length < 2)
    if (bad.length) { ElMessage.error('这些词少于 2 个字，保存后不会生效：' + bad.join('、')); return }
    if (wordCount(raw) > 200) { ElMessage.error('敏感词最多 200 个'); return }
  } else if (value === '' || value === null || value === undefined) {
    ElMessage.warning('值不能为空'); return
  }
  if (isFee(key)) {
    const v = Number(value)
    if (!Number.isFinite(v) || v < 0 || v > 1) {
      ElMessage.error('费率取值范围 [0,1]'); return
    }
  }
  if (valueType === 'INT' && !/^-?\d+$/.test(String(value).trim())) {
    ElMessage.error('整数类型需为数字'); return
  }
  if (valueType === 'BOOL' && !['0', '1'].includes(String(value).trim())) {
    ElMessage.error('布尔类型只接受 0 或 1'); return
  }
  try {
    await put('/mk/api/admin/configs/' + encodeURIComponent(key), { value: String(value).trim() })
    ElMessage.success('已保存')
    dlg.value = false
    load()
  } catch (e) { showErr(e) }
}
onMounted(load)
</script>

<template>
  <div class="page-card">
    <div class="filter-bar">
      <el-input v-model="kw" placeholder="参数键搜索" clearable @keyup.enter="load" style="width:240px" />
      <el-button type="primary" @click="load">查询</el-button>
      <span style="color:#909399;font-size:12px">只能修改既有键的值；新增键需走 sql/migrate/ 迁移</span>
    </div>
    <el-table :data="rows" v-loading="loading" stripe>
      <el-table-column prop="key" label="参数键" min-width="240" />
      <el-table-column prop="value" label="当前值" min-width="160" />
      <el-table-column prop="valueType" label="类型" width="90" />
      <el-table-column prop="remark" label="说明" min-width="220" />
      <el-table-column label="操作" width="90" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">修改</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dlg" width="460px" :title="'修改参数：' + current.key">
      <el-form label-width="70px">
        <el-form-item label="当前值"><span class="num">{{ current.oldValue }}</span></el-form-item>
        <el-form-item label="新值">
          <el-input v-if="current.key === WORDS_KEY" v-model="current.value" type="textarea" :rows="6"
                    placeholder="每行一个词，或用逗号/顿号分隔；少于 2 字的词不会生效" />
          <el-input v-else v-model="current.value" :placeholder="isFee(current.key) ? '[0,1]，如 0.02' : ''" />
          <span v-if="current.key === WORDS_KEY" style="color:#909399;font-size:12px">
            已填 {{ wordCount(current.value) }} 个有效词；清空则只使用后端内置词表
          </span>
        </el-form-item>
        <el-form-item label="说明"><span style="color:#909399">{{ current.remark || '—' }}</span></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>
