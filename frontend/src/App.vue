<script setup>
import { nextTick, ref } from 'vue'

// 开发环境由 vite 代理到 http://localhost:9090，后端 context-path 为 /api
const API_BASE = '/api'

/* ---------------- 账单导入 ---------------- */
const fileInput = ref(null)
const uploading = ref(false)
const uploadStatus = ref('')
const uploadFailed = ref(false)

async function importBill() {
  const file = fileInput.value?.files?.[0]
  if (!file) {
    uploadStatus.value = '请先选择一个 .xlsx 文件'
    uploadFailed.value = true
    return
  }

  const form = new FormData()
  form.append('file', file)

  uploading.value = true
  uploadFailed.value = false
  uploadStatus.value = '导入中…'
  try {
    const resp = await fetch(`${API_BASE}/bill/importBill`, {
      method: 'POST',
      body: form
    })
    const text = await resp.text()
    uploadFailed.value = !resp.ok
    uploadStatus.value = resp.ok ? text : `导入失败（${resp.status}）：${text}`
  } catch (e) {
    uploadFailed.value = true
    uploadStatus.value = `请求失败：${e.message}`
  } finally {
    uploading.value = false
  }
}

/* ---------------- AI 对话 ---------------- */
const messages = ref([
  { role: 'assistant', content: '你好，我是你的 AI 助手，可以问我账单相关的问题。' }
])
const question = ref('')
const sending = ref(false)
const chatBox = ref(null)

async function send() {
  const text = question.value.trim()
  if (!text || sending.value) return

  messages.value.push({ role: 'user', content: text })
  question.value = ''
  sending.value = true
  try {
    const resp = await fetch(`${API_BASE}/chat/chat`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ value: text })
    })
    const result = await resp.json()
    if (result.code === '0000') {
      messages.value.push({ role: 'assistant', content: result.data })
    } else {
      messages.value.push({
        role: 'assistant',
        content: `请求失败：${result.message || '未知错误'}`,
        error: true
      })
    }
  } catch (e) {
    messages.value.push({
      role: 'assistant',
      content: `请求失败：${e.message}`,
      error: true
    })
  } finally {
    sending.value = false
    await nextTick()
    if (chatBox.value) chatBox.value.scrollTop = chatBox.value.scrollHeight
  }
}
</script>

<template>
  <main class="page">
    <h1>Spring AI 极简前端</h1>

    <section class="card">
      <h2>导入账单</h2>
      <div class="row">
        <input ref="fileInput" type="file" accept=".xlsx" />
        <button :disabled="uploading" @click="importBill">
          {{ uploading ? '导入中…' : '上传并导入' }}
        </button>
      </div>
      <p v-if="uploadStatus" class="status" :class="{ error: uploadFailed }">
        {{ uploadStatus }}
      </p>
    </section>

    <section class="card">
      <h2>AI 对话</h2>
      <div ref="chatBox" class="chat">
        <div
          v-for="(msg, i) in messages"
          :key="i"
          class="msg"
          :class="[msg.role, { error: msg.error }]"
        >
          {{ msg.content }}
        </div>
        <div v-if="sending" class="msg assistant pending">AI 正在思考…</div>
      </div>
      <div class="row">
        <input
          v-model="question"
          type="text"
          placeholder="输入消息，回车发送"
          :disabled="sending"
          @keyup.enter="send"
        />
        <button :disabled="sending || !question.trim()" @click="send">发送</button>
      </div>
    </section>
  </main>
</template>

<style scoped>
.page {
  max-width: 760px;
  margin: 0 auto;
  padding: 32px 16px 48px;
}

h1 {
  margin: 0 0 20px;
  font-size: 22px;
}

.card {
  margin-bottom: 16px;
  padding: 16px;
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 10px;
}

h2 {
  margin: 0 0 12px;
  font-size: 15px;
  color: #374151;
}

.row {
  display: flex;
  gap: 8px;
}

input[type='file'] {
  flex: 1;
  min-width: 0;
  padding: 6px 0;
  font-size: 13px;
}

input[type='text'] {
  flex: 1;
  min-width: 0;
  padding: 8px 10px;
  font-size: 14px;
  border: 1px solid #d1d5db;
  border-radius: 6px;
  outline: none;
}

input[type='text']:focus {
  border-color: #2563eb;
}

button {
  padding: 8px 16px;
  font-size: 14px;
  color: #fff;
  background: #2563eb;
  border: none;
  border-radius: 6px;
  cursor: pointer;
}

button:disabled {
  background: #9ca3af;
  cursor: not-allowed;
}

.status {
  margin: 10px 0 0;
  font-size: 13px;
  color: #059669;
}

.status.error {
  color: #b91c1c;
}

.chat {
  display: flex;
  flex-direction: column;
  gap: 8px;
  height: 320px;
  padding: 12px;
  margin-bottom: 12px;
  overflow-y: auto;
  background: #f9fafb;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
}

.msg {
  max-width: 82%;
  padding: 8px 12px;
  font-size: 14px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-word;
  border-radius: 8px;
}

.msg.user {
  align-self: flex-end;
  color: #fff;
  background: #2563eb;
}

.msg.assistant {
  align-self: flex-start;
  background: #fff;
  border: 1px solid #e5e7eb;
}

.msg.error {
  color: #b91c1c;
  border-color: #fca5a5;
}

.msg.pending {
  color: #6b7280;
}
</style>
