import { defineStore } from 'pinia'
import { ref } from 'vue'
import { chatApi, type ChatMessage, type ChatSession } from '@/api/chat'

export const useChatStore = defineStore('chat', () => {
  const sessions = ref<ChatSession[]>([])
  const currentId = ref<number | null>(null)
  const messages = ref<ChatMessage[]>([])
  const streaming = ref(false)
  const models = ref<{ key: string; name: string }[]>([])

  async function loadSessions() {
    sessions.value = await chatApi.listSessions()
  }
  async function loadModels() {
    if (!models.value.length) models.value = await chatApi.listModels()
  }
  async function loadMessages(id: number) {
    currentId.value = id
    messages.value = await chatApi.listMessages(id)
  }
  async function newSession(modelKey: string, datasetIds: number[]) {
    const s = await chatApi.createSession({ modelKey, datasetIds })
    sessions.value.unshift(s)
    currentId.value = s.id
    messages.value = []
    return s
  }
  async function removeSession(id: number) {
    await chatApi.deleteSession(id)
    sessions.value = sessions.value.filter((s) => s.id !== id)
    if (currentId.value === id) {
      currentId.value = null
      messages.value = []
    }
  }

  return {
    sessions,
    currentId,
    messages,
    streaming,
    models,
    loadSessions,
    loadModels,
    loadMessages,
    newSession,
    removeSession
  }
})
