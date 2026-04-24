import http from './http'

export interface ChatSession {
  id: number
  title: string
  modelKey: string
  datasetIds: number[]
  createdAt: string
}
export interface ChatMessage {
  id: number
  sessionId: number
  role: 'user' | 'assistant' | 'system'
  content: string
  attachments?: any[]
  createdAt: string
}

export const chatApi = {
  listSessions: () => http.get<any, ChatSession[]>('/chat/sessions'),
  createSession: (data: { title?: string; modelKey: string; datasetIds: number[] }) =>
    http.post<any, ChatSession>('/chat/sessions', data),
  renameSession: (id: number, title: string) =>
    http.put(`/chat/sessions/${id}`, { title }),
  deleteSession: (id: number) => http.delete(`/chat/sessions/${id}`),
  listMessages: (sessionId: number) =>
    http.get<any, ChatMessage[]>(`/chat/sessions/${sessionId}/messages`),
  listModels: () =>
    http.get<any, { key: string; name: string }[]>('/chat/models')
}
