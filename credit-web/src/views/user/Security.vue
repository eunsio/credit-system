<template>
  <div>
    <div class="page-header animate-in">
      <h2>安全中心</h2>
      <p>保护您的账户安全</p>
    </div>

    <el-row :gutter="20">
      <el-col :span="12">
        <el-card shadow="never">
          <template #header>
            <div style="display: flex; align-items: center; gap: 8px">
              <el-icon color="#409EFF" :size="20"><Iphone /></el-icon>
              <span>绑定手机号</span>
            </div>
          </template>
          <el-form :model="phoneForm" label-width="100px" size="default">
            <el-form-item label="当前手机号">
              <el-input v-model="currentPhone" disabled>
                <template #prefix>
                  <!-- <el-icon><Phone /></el-icon> -->
                </template>
              </el-input>
            </el-form-item>
            <el-form-item label="新手机号">
              <el-input v-model="phoneForm.phone" placeholder="请输入新手机号" maxlength="20">
                <template #prefix>
                  <el-icon><Iphone /></el-icon>
                </template>
              </el-input>
            </el-form-item>
            <el-form-item label="验证码">
              <div style="display: flex; gap: 10px; width: 100%">
                <el-input v-model="phoneForm.code" placeholder="6位验证码" maxlength="6" style="flex: 1" disabled>
                  <template #prefix>
                    <el-icon><Message /></el-icon>
                  </template>
                </el-input>
              </div>
              <div style="font-size: 12px; color: #909399; line-height: 1.6; margin-top: 4px">
                短信验证码服务尚未接入，暂不支持验证码校验；修改手机号仅保存号码。
              </div>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="handleBindPhone">保存手机号</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>

      <el-col :span="12">
        <el-card shadow="never">
          <template #header>
            <div style="display: flex; align-items: center; gap: 8px">
              <el-icon color="#e6a23c" :size="20"><Lock /></el-icon>
              <span>修改密码</span>
            </div>
          </template>
          <el-form :model="pwdForm" label-width="100px" size="default">
            <el-form-item label="原密码">
              <el-input v-model="pwdForm.oldPassword" type="password" show-password maxlength="100">
                <template #prefix>
                  <el-icon><Unlock /></el-icon>
                </template>
              </el-input>
            </el-form-item>
            <el-form-item label="新密码">
              <el-input v-model="pwdForm.newPassword" type="password" show-password maxlength="100">
                <template #prefix>
                  <el-icon><CircleCheck /></el-icon>
                </template>
              </el-input>
            </el-form-item>
            <el-form-item label="确认密码">
              <el-input v-model="pwdForm.confirmPassword" type="password" show-password maxlength="100">
                <template #prefix>
                  <el-icon><CircleCheck /></el-icon>
                </template>
              </el-input>
            </el-form-item>
            <el-form-item>
              <el-button type="warning" @click="handleChangePwd">修改密码</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import { Iphone, Lock, Unlock, Message, CircleCheck } from '@element-plus/icons-vue'
import { updatePassword, updateUserInfo } from '@/api/user'

const userInfo = JSON.parse(localStorage.getItem('userInfo') || '{}')
const currentPhone = ref(userInfo.phone || '未绑定')

const phoneForm = reactive({ phone: '', code: '' })
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

// 短信验证码能力尚未接入短信服务商：当前仅保存手机号，不做验证码校验（避免用固定码伪装校验）
async function handleBindPhone() {
  if (!phoneForm.phone) { ElMessage.warning('请输入新手机号'); return }
  if (!/^1[3-9]\d{9}$/.test(phoneForm.phone)) { ElMessage.warning('请输入正确的手机号'); return }
  try {
    await updateUserInfo({ phone: phoneForm.phone })
    userInfo.phone = phoneForm.phone
    localStorage.setItem('userInfo', JSON.stringify(userInfo))
    currentPhone.value = phoneForm.phone
    ElMessage.success('手机号已更新')
    phoneForm.phone = ''
  } catch { /* 错误提示由请求拦截器统一处理 */ }
}

async function handleChangePwd() {
  if (!pwdForm.oldPassword || !pwdForm.newPassword) { ElMessage.warning('请填写完整'); return }
  if (pwdForm.newPassword !== pwdForm.confirmPassword) { ElMessage.warning('两次密码不一致'); return }
  try {
    await updatePassword(pwdForm.oldPassword, pwdForm.newPassword)
    ElMessage.success('密码修改成功，请重新登录')
    localStorage.removeItem('token'); localStorage.removeItem('userInfo')
    window.location.href = '/login'
  } catch { /* 错误提示由请求拦截器统一处理 */ }
}
</script>

<style scoped>
</style>
