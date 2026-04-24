<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import {
  ElMessage,
  ElMessageBox,
  type UploadRawFile,
  type UploadRequestOptions
} from 'element-plus'
import {
  Plus,
  Promotion,
  Delete,
  EditPen,
  Paperclip,
  ChatDotRound,
  CircleClose
} from '@element-plus/icons-vue'
import { fetchEventSource } from '@microsoft/fetch-event-source'
import { useChatStore } from '@/stores/chat'
import { useAuthStore } from '@/stores/auth'
import { chatApi } from '@/api/chat'
import { kbApi, type KbDataset } from '@/api/kb'
import { payApi } from '@/api/pay'

const store = useChatStore()
const auth = useAuthStore()

const datasets = ref<KbDataset[]>([])
function datasetFullLabel(d: KbDataset) {
  return d.folderName ? `${d.folderName} / ${d.name}` : d.name
}
const datasetGroups = computed(() => {
  const map = new Map<string, KbDataset[]>()
  for (const d of datasets.value) {
    const key = d.folderName || '未分组'
    if (!map.has(key)) map.set(key, [])
    map.get(key)!.push(d)
  }
  return Array.from(map, ([label, items]) => ({ label, items }))
})
const selectedModel = ref<string>('')
const selectedDatasets = ref<number[]>([])
const input = ref('')
const uploading = ref(false)
const attachments = ref<{ objectKey: string; filename: string; mime: string; url?: string }[]>([])
const msgContainer = ref<HTMLElement>()
const quota = ref<{ total: number; used: number; remain: number }>({ total: 0, used: 0, remain: 0 })
let abortCtrl: AbortController | null = null

const currentSession = computed(() =>
  store.sessions.find((s) => s.id === store.currentId)
)

async function refreshQuota() {
  try {
    const q = await payApi.myQuota()
    quota.value = { total: q.total, used: q.used, remain: q.remain }
  } catch {}
}

onMounted(async () => {
  await Promise.all([store.loadModels(), store.loadSessions(), loadDatasets(), refreshQuota()])
  if (store.models.length && !selectedModel.value) selectedModel.value = store.models[0].key
  if (store.sessions.length) {
    await switchSession(store.sessions[0].id)
  }
})

async function loadDatasets() {
  datasets.value = await kbApi.listMyDatasets()
}

async function switchSession(id: number) {
  await store.loadMessages(id)
  const s = currentSession.value
  if (s) {
    selectedModel.value = s.modelKey
    selectedDatasets.value = s.datasetIds || []
  }
  await nextTick()
  scrollBottom()
}

async function newSession() {
  if (!selectedModel.value) {
    ElMessage.warning('请先选择模型')
    return
  }
  await store.newSession(selectedModel.value, selectedDatasets.value)
}

async function renameSession(id: number, oldTitle: string) {
  const { value } = await ElMessageBox.prompt('修改会话名称', '重命名', {
    inputValue: oldTitle
  }).catch(() => ({ value: null as any }))
  if (!value) return
  await chatApi.renameSession(id, value)
  const s = store.sessions.find((x) => x.id === id)
  if (s) s.title = value
}

async function removeSession(id: number) {
  await ElMessageBox.confirm('删除该会话？历史消息将一并删除', '提示', {
    type: 'warning'
  }).catch(() => null)
  await store.removeSession(id)
}

function scrollBottom() {
  nextTick(() => {
    if (msgContainer.value) msgContainer.value.scrollTop = msgContainer.value.scrollHeight
  })
}

watch(() => store.messages.length, scrollBottom)

async function uploadAttachment(opt: UploadRequestOptions) {
  uploading.value = true
  try {
    const fd = new FormData()
    fd.append('file', opt.file as UploadRawFile)
    const res = await fetch(`${import.meta.env.VITE_API_BASE}/chat/upload`, {
      method: 'POST',
      body: fd,
      headers: { Authorization: `Bearer ${auth.token}` }
    })
    const data = await res.json()
    if (data.code !== 0 && data.code !== 200) throw new Error(data.msg || '上传失败')
    attachments.value.push(data.data)
    ElMessage.success('已附件：' + data.data.filename)
  } catch (e: any) {
    ElMessage.error(e.message)
  } finally {
    uploading.value = false
  }
}

function removeAttachment(i: number) {
  attachments.value.splice(i, 1)
}

async function send() {
  if (store.streaming) return
  const content = input.value.trim()
  if (!content && !attachments.value.length) return
  if (!selectedModel.value) {
    ElMessage.warning('请先选择模型')
    return
  }
  if (quota.value.remain <= 0) {
    ElMessage.warning('今日对话次数已用完，请购买套餐')
    return
  }

  let sessionId = store.currentId
  if (!sessionId) {
    const s = await store.newSession(selectedModel.value, selectedDatasets.value)
    sessionId = s.id
  }

  const userMsg = {
    id: Date.now(),
    sessionId: sessionId!,
    role: 'user' as const,
    content,
    attachments: [...attachments.value],
    createdAt: new Date().toISOString()
  }
  store.messages.push(userMsg)
  store.messages.push({
    id: Date.now() + 1,
    sessionId: sessionId!,
    role: 'assistant' as const,
    content: '',
    createdAt: new Date().toISOString()
  })
  const assistant = store.messages[store.messages.length - 1]

  const sendAttachments = [...attachments.value]
  input.value = ''
  attachments.value = []
  store.streaming = true
  scrollBottom()

  abortCtrl = new AbortController()
  try {
    await fetchEventSource(`${import.meta.env.VITE_API_BASE}/chat/stream`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${auth.token}`
      },
      body: JSON.stringify({
        sessionId,
        modelKey: selectedModel.value,
        datasetIds: selectedDatasets.value,
        content,
        attachments: sendAttachments
      }),
      signal: abortCtrl.signal,
      openWhenHidden: true,
      onmessage(ev) {
        if (ev.event === 'done') return
        if (ev.event === 'error') {
          ElMessage.error(ev.data || '对话失败')
          return
        }
        try {
          const d = JSON.parse(ev.data)
          if (d.delta) {
            assistant.content += d.delta
            scrollBottom()
          }
        } catch {
          assistant.content += ev.data
          scrollBottom()
        }
      },
      onerror(err) {
        throw err
      }
    })
  } catch (e: any) {
    if (e?.name !== 'AbortError') ElMessage.error(e.message || '对话中断')
  } finally {
    store.streaming = false
    abortCtrl = null
    refreshQuota()
  }
}

function stop() {
  abortCtrl?.abort()
  store.streaming = false
}

function onEnter(e: KeyboardEvent) {
  if (e.shiftKey) return
  e.preventDefault()
  send()
}
</script>

<template>
  <div class="chat-wrap">
    <aside class="sess-col">
      <el-button type="primary" :icon="Plus" class="new-btn" @click="newSession">新建对话</el-button>
      <div class="sess-list">
        <div
          v-for="s in store.sessions"
          :key="s.id"
          class="sess-item"
          :class="{ active: s.id === store.currentId }"
          @click="switchSession(s.id)"
        >
          <el-icon><ChatDotRound /></el-icon>
          <span class="t">{{ s.title || '未命名会话' }}</span>
          <div class="acts" @click.stop>
            <el-button link :icon="EditPen" @click="renameSession(s.id, s.title)" />
            <el-button link :icon="Delete" @click="removeSession(s.id)" />
          </div>
        </div>
        <el-empty v-if="!store.sessions.length" description="暂无会话" :image-size="80" />
      </div>
    </aside>

    <main class="chat-col">
      <header class="chat-header">
        <div class="title">{{ currentSession?.title || '新对话' }}</div>
        <div class="ctrl">
          <el-select v-model="selectedModel" placeholder="选择模型" style="width: 160px">
            <el-option v-for="m in store.models" :key="m.key" :label="m.name" :value="m.key" />
          </el-select>
          <el-select
            v-model="selectedDatasets"
            multiple
            collapse-tags
            collapse-tags-tooltip
            filterable
            placeholder="知识库（可选）"
            style="width: 240px"
          >
            <el-option-group
              v-for="g in datasetGroups"
              :key="g.label"
              :label="g.label"
            >
              <el-option
                v-for="d in g.items"
                :key="d.id"
                :label="datasetFullLabel(d)"
                :value="d.id"
              >
                <span>{{ d.name }}</span>
                <span style="float: right; color: #9ca3af; font-size: 12px">
                  {{ d.fileCount ?? 0 }}文件
                </span>
              </el-option>
            </el-option-group>
          </el-select>
          <el-tag :type="quota.remain > 0 ? 'success' : 'danger'" effect="light">
            今日剩余 {{ quota.remain }}/{{ quota.total }}
          </el-tag>
        </div>
      </header>

      <div class="msgs" ref="msgContainer">
        <div v-if="!store.messages.length" class="empty">
          <el-icon :size="48" color="#a5b4fc"><ChatDotRound /></el-icon>
          <div class="hint">开始一段新的对话吧</div>
        </div>
        <div v-for="m in store.messages" :key="m.id" class="msg" :class="m.role">
          <el-avatar :size="36" class="avt">
            {{ m.role === 'user' ? (auth.user?.username?.charAt(0).toUpperCase() || 'U') : 'AI' }}
          </el-avatar>
          <div class="bubble">
            <div v-if="m.attachments && m.attachments.length" class="atts">
              <div v-for="(a, i) in m.attachments" :key="i" class="att">
                <el-icon><Paperclip /></el-icon>{{ a.filename }}
              </div>
            </div>
            <div class="content">{{ m.content || (m.role === 'assistant' && store.streaming ? '正在思考…' : '') }}</div>
          </div>
        </div>
      </div>

      <div class="composer">
        <div v-if="attachments.length" class="att-list">
          <el-tag
            v-for="(a, i) in attachments"
            :key="i"
            closable
            type="info"
            @close="removeAttachment(i)"
          >
            <el-icon><Paperclip /></el-icon>{{ a.filename }}
          </el-tag>
        </div>
        <div class="box">
          <el-upload
            :show-file-list="false"
            :http-request="uploadAttachment"
            :disabled="uploading || store.streaming"
          >
            <el-button :icon="Paperclip" text :loading="uploading" />
          </el-upload>
          <el-input
            v-model="input"
            type="textarea"
            :autosize="{ minRows: 1, maxRows: 6 }"
            resize="none"
            placeholder="输入消息（Shift+Enter 换行）"
            @keydown.enter="onEnter"
          />
          <el-button
            v-if="!store.streaming"
            type="primary"
            :icon="Promotion"
            :disabled="!input.trim() && !attachments.length"
            @click="send"
          >发送</el-button>
          <el-button v-else type="danger" :icon="CircleClose" @click="stop">停止</el-button>
        </div>
      </div>
    </main>
  </div>
</template>

<style lang="scss" scoped>
.chat-wrap {
  display: flex;
  height: 100%;
  background: #fff;
}
.sess-col {
  width: 260px;
  border-right: 1px solid #e5e7eb;
  display: flex;
  flex-direction: column;
  .new-btn {
    margin: 12px;
  }
  .sess-list {
    flex: 1;
    overflow: auto;
    padding: 0 8px 16px;
  }
}
.sess-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 8px;
  cursor: pointer;
  color: #374151;
  font-size: 14px;
  transition: background 0.15s;
  &:hover {
    background: #f3f4f6;
    .acts {
      visibility: visible;
    }
  }
  &.active {
    background: #eef2ff;
    color: #4338ca;
  }
  .t {
    flex: 1;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .acts {
    visibility: hidden;
    display: flex;
    gap: 2px;
  }
}
.chat-col {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.chat-header {
  height: 64px;
  padding: 0 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid #e5e7eb;
  .title {
    font-size: 15px;
    font-weight: 600;
    color: #1f2937;
    flex: 1;
    min-width: 0;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .ctrl {
    display: flex;
    align-items: center;
    gap: 10px;
  }
}
.msgs {
  flex: 1;
  overflow: auto;
  padding: 24px;
  background: #fafafa;
}
.empty {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #9ca3af;
  .hint {
    margin-top: 12px;
    font-size: 14px;
  }
}
.msg {
  display: flex;
  gap: 12px;
  margin-bottom: 20px;
  .avt {
    background: linear-gradient(135deg, #6366f1, #8b5cf6);
    color: #fff;
    font-size: 14px;
    flex-shrink: 0;
  }
  .bubble {
    max-width: 720px;
    padding: 12px 16px;
    border-radius: 12px;
    background: #fff;
    border: 1px solid #e5e7eb;
    white-space: pre-wrap;
    word-break: break-word;
    line-height: 1.7;
    color: #111827;
    font-size: 14px;
  }
  .atts {
    margin-bottom: 8px;
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    .att {
      display: inline-flex;
      align-items: center;
      gap: 4px;
      padding: 2px 8px;
      background: #f1f5f9;
      color: #475569;
      border-radius: 6px;
      font-size: 12px;
    }
  }
  &.user {
    flex-direction: row-reverse;
    .avt {
      background: linear-gradient(135deg, #10b981, #06b6d4);
    }
    .bubble {
      background: #eef2ff;
      border-color: #c7d2fe;
    }
  }
}
.composer {
  border-top: 1px solid #e5e7eb;
  padding: 12px 20px 16px;
  background: #fff;
  .att-list {
    margin-bottom: 8px;
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }
  .box {
    display: flex;
    align-items: flex-end;
    gap: 8px;
    background: #f9fafb;
    border: 1px solid #e5e7eb;
    border-radius: 12px;
    padding: 8px;
    :deep(.el-textarea__inner) {
      box-shadow: none !important;
      background: transparent;
      resize: none;
    }
  }
}
</style>
