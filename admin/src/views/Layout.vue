<script setup>
// Layout：侧边菜单来自 AD03（按角色下发），路由 meta.title 做页签标题
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { post, getToken, getMenus, getAdminInfo, fetchMenus, clearToken } from '../api'
import { showErr } from '../err'

const route = useRoute()
const router = useRouter()
const menus = ref(getMenus())
const adminName = ref('')
const roleName = ref('')

const pwdDlg = ref(false)
const pwdSaving = ref(false)
const pwdForm = ref({ oldPassword: '', newPassword: '', confirmPassword: '' })

function syncAdminInfo() {
  const admin = getAdminInfo()
  adminName.value = admin?.realName || admin?.username || ''
  roleName.value = admin?.roleCode || ''
}

onMounted(async () => {
  syncAdminInfo()
  if (getMenus().length && getAdminInfo()) {
    menus.value = getMenus()
    return
  }
  try {
    // 路由守卫在导航前已首拉过（fetchMenus 单飞）；缓存缺失时再补拉一次
    const data = await fetchMenus()
    menus.value = data && data.length ? data : menus.value
    syncAdminInfo()
  } catch {
    // 401 已在 api.js 统一跳登录
  }
})

function openPwdDialog() {
  pwdForm.value = { oldPassword: '', newPassword: '', confirmPassword: '' }
  pwdDlg.value = true
}

async function submitPwd() {
  const { oldPassword, newPassword, confirmPassword } = pwdForm.value
  if (!oldPassword || !newPassword || !confirmPassword) {
    ElMessage.warning('请填写完整密码信息')
    return
  }
  if (newPassword.length < 8) {
    ElMessage.warning('新密码至少 8 位')
    return
  }
  if (newPassword !== confirmPassword) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  pwdSaving.value = true
  try {
    await post('/mk/api/admin/me/password', { oldPassword, newPassword })
    ElMessage.success('密码已修改，请重新登录')
    pwdDlg.value = false
    clearToken()
    router.push('/login')
  } catch (e) {
    showErr(e)
  } finally {
    pwdSaving.value = false
  }
}

async function onLogout() {
  await ElMessageBox.confirm('确定退出登录？', '提示', { type: 'warning' })
  try { await post('/mk/api/admin/logout') } catch { /* 已退出即达成目的 */ }
  clearToken()
  router.push('/login')
}
</script>

<template>
  <el-container class="layout">
    <el-aside class="aside">
      <div class="logo"><span class="dot"></span>校园集市管理台</div>
      <el-menu :default-active="route.path" router background-color="transparent" text-color="#cfd0d8"
               active-text-color="#ffffff">
        <el-menu-item v-for="m in menus" :key="m.key" :index="m.path">
          <span>{{ m.name }}</span>
        </el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <div style="font-weight:600">{{ route.meta.title }}</div>
        <div style="display:flex;align-items:center;gap:12px">
          <span style="color:#909399">{{ adminName }}（{{ roleName }}）</span>
          <el-button link type="primary" @click="openPwdDialog">修改密码</el-button>
          <el-button link type="danger" @click="onLogout">退出</el-button>
        </div>
      </el-header>
      <el-main class="main">
        <router-view v-if="getToken()" />
      </el-main>
    </el-container>

    <el-dialog v-model="pwdDlg" title="修改密码" width="420px">
      <el-form label-width="88px" @keyup.enter="submitPwd">
        <el-form-item label="当前密码" required>
          <el-input v-model="pwdForm.oldPassword" type="password" show-password placeholder="输入当前密码" />
        </el-form-item>
        <el-form-item label="新密码" required>
          <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="至少 8 位" />
        </el-form-item>
        <el-form-item label="确认新密码" required>
          <el-input v-model="pwdForm.confirmPassword" type="password" show-password placeholder="再次输入新密码" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdDlg = false">取消</el-button>
        <el-button type="primary" :loading="pwdSaving" @click="submitPwd">确认修改</el-button>
      </template>
    </el-dialog>
  </el-container>
</template>
