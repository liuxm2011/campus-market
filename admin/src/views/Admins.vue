<script setup>
// AD37~AD39 管理员管理
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { get, post, put } from '../api'
import { showErr } from '../err'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = 20
const createDlg = ref(false)
const editDlg = ref(false)
const resetDlg = ref(false)
const editing = ref(null)
const resetTarget = ref(null)
const form = ref({})
const resetForm = ref({ newPassword: '', confirmPassword: '' })
const roles = ref([])
const schools = ref([])

async function load() {
  loading.value = true
  try {
    const data = await get(`/mk/api/admin/admins?page=${page.value}&pageSize=${pageSize}`)
    rows.value = data.list
    total.value = data.total
  } catch (e) { showErr(e) } finally { loading.value = false }
}
async function loadRoles() {
  try { roles.value = await get('/mk/api/admin/roles') } catch { /* 非超管没有 role 权限时忽略 */ }
}
async function loadSchools() {
  try {
    const data = await get('/mk/api/admin/schools?page=1&pageSize=200')
    schools.value = data?.list || []
  } catch { /* 无学校权限时忽略 */ }
}
function openCreate() {
  form.value = { username: '', password: '', realName: '', roleId: undefined, schoolId: null }
  createDlg.value = true
}
async function submitCreate() {
  const f = form.value
  if (!f.username || !f.password || !f.realName || !f.roleId) {
    ElMessage.warning('用户名/密码/姓名/角色必填'); return
  }
  if (f.password.length < 8) { ElMessage.warning('密码至少 8 位'); return }
  try {
    await post('/mk/api/admin/admins', {
      username: f.username.trim(), password: f.password, realName: f.realName.trim(),
      roleId: f.roleId, schoolId: f.schoolId || null
    })
    ElMessage.success('已创建（初始密码需妥善告知本人）')
    createDlg.value = false
    load()
  } catch (e) { showErr(e) }
}
function openEdit(row) {
  editing.value = row
  form.value = {
    realName: row.realName, roleId: Number(row.roleId),
    schoolId: row.schoolId ? Number(row.schoolId) : null, status: row.status
  }
  editDlg.value = true
}
async function submitEdit() {
  try {
    await put('/mk/api/admin/admins/' + editing.value.id, {
      ...form.value,
      schoolId: form.value.schoolId || null
    })
    ElMessage.success('已保存')
    editDlg.value = false
    load()
  } catch (e) { showErr(e) }
}
function openReset(row) {
  resetTarget.value = row
  resetForm.value = { newPassword: '', confirmPassword: '' }
  resetDlg.value = true
}
async function submitReset() {
  const { newPassword, confirmPassword } = resetForm.value
  if (!newPassword || newPassword.length < 8) {
    ElMessage.warning('新密码至少 8 位')
    return
  }
  if (newPassword !== confirmPassword) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  try {
    await post(`/mk/api/admin/admins/${resetTarget.value.id}/reset-password`, { newPassword })
    ElMessage.success('密码已重置')
    resetDlg.value = false
  } catch (e) { showErr(e) }
}
async function toggleStatus(row) {
  const to = row.status === 0 ? 1 : 0
  await ElMessageBox.confirm(`确认${to === 1 ? '停用' : '启用'}「${row.username}」？`, '提示', { type: 'warning' })
  try {
    await put('/mk/api/admin/admins/' + row.id, { status: to })
    ElMessage.success('已操作')
    load()
  } catch (e) { showErr(e) }
}
onMounted(() => { load(); loadRoles(); loadSchools() })
</script>

<template>
  <div class="page-card">
    <div class="filter-bar">
      <el-button type="primary" @click="openCreate">新增管理员</el-button>
    </div>
    <el-table :data="rows" v-loading="loading" stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="username" label="用户名" width="120" />
      <el-table-column prop="realName" label="姓名" width="110" />
      <el-table-column prop="roleName" label="角色" width="130" />
      <el-table-column prop="schoolName" label="数据范围" min-width="130">
        <template #default="{ row }">{{ row.schoolName || '全平台' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="80">
        <template #default="{ row }">
          <el-tag :type="row.status === 0 ? 'success' : 'danger'" size="small">{{ row.status === 0 ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="lastLoginTime" label="最近登录" width="160" />
      <el-table-column label="操作" width="210" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="warning" @click="openReset(row)">重置密码</el-button>
          <el-button link :type="row.status === 0 ? 'danger' : 'success'" @click="toggleStatus(row)">
            {{ row.status === 0 ? '停用' : '启用' }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination background layout="total, prev, pager, next" :total="total"
                     :current-page="page" :page-size="pageSize"
                     @current-change="p => { page = p; load() }" />
    </div>

    <el-dialog v-model="createDlg" title="新增管理员" width="460px">
      <el-form label-width="80px">
        <el-form-item label="用户名" required><el-input v-model="form.username" /></el-form-item>
        <el-form-item label="初始密码" required>
          <el-input v-model="form.password" type="password" show-password placeholder="至少 8 位" />
        </el-form-item>
        <el-form-item label="姓名" required><el-input v-model="form.realName" /></el-form-item>
        <el-form-item label="角色" required>
          <el-select v-model="form.roleId" placeholder="选择角色" style="width:100%">
            <el-option v-for="r in roles" :key="r.id" :value="Number(r.id)" :label="`${r.name}（${r.code}）`" />
          </el-select>
        </el-form-item>
        <el-form-item label="数据范围">
          <el-select v-model="form.schoolId" clearable filterable placeholder="全平台（不限学校）" style="width:100%">
            <el-option v-for="s in schools" :key="s.id" :value="Number(s.id)" :label="s.name" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createDlg = false">取消</el-button>
        <el-button type="primary" @click="submitCreate">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editDlg" :title="'编辑：' + editing?.username" width="460px">
      <el-form label-width="80px">
        <el-form-item label="姓名"><el-input v-model="form.realName" /></el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.roleId" style="width:100%">
            <el-option v-for="r in roles" :key="r.id" :value="Number(r.id)" :label="`${r.name}（${r.code}）`" />
          </el-select>
        </el-form-item>
        <el-form-item label="数据范围">
          <el-select v-model="form.schoolId" clearable filterable placeholder="全平台（不限学校）" style="width:100%">
            <el-option v-for="s in schools" :key="s.id" :value="Number(s.id)" :label="s.name" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="0">启用</el-radio><el-radio :value="1">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editDlg = false">取消</el-button>
        <el-button type="primary" @click="submitEdit">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="resetDlg" :title="'重置密码：' + resetTarget?.username" width="420px">
      <el-form label-width="88px" @keyup.enter="submitReset">
        <el-form-item label="新密码" required>
          <el-input v-model="resetForm.newPassword" type="password" show-password placeholder="至少 8 位" />
        </el-form-item>
        <el-form-item label="确认新密码" required>
          <el-input v-model="resetForm.confirmPassword" type="password" show-password placeholder="再次输入新密码" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resetDlg = false">取消</el-button>
        <el-button type="primary" @click="submitReset">确认重置</el-button>
      </template>
    </el-dialog>
  </div>
</template>
