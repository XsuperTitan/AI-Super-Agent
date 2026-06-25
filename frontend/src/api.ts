import type { ChatMessage, ChatSession, HotItem, HotKeyword, PgvectorSmokeResult, Report, SystemStatus } from './types'

const jsonHeaders = { 'Content-Type': 'application/json' }
const apiBase = (import.meta.env.VITE_API_BASE_URL ?? '').replace(/\/$/, '')

function apiUrl(path: string) {
  return `${apiBase}${path}`
}

async function request<T>(url: string, init?: RequestInit): Promise<T> {
  const response = await fetch(apiUrl(url), init)
  if (!response.ok) {
    const error = await response.json().catch(() => ({ message: response.statusText }))
    throw new Error(error.message || response.statusText)
  }
  return response.json() as Promise<T>
}

export const api = {
  createSession: (title?: string) =>
    request<ChatSession>('/api/chat/sessions', {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({ title }),
    }),
  sessions: () => request<ChatSession[]>('/api/chat/sessions'),
  messages: (sessionId: string) => request<ChatMessage[]>(`/api/chat/sessions/${sessionId}/messages`),
  createKeyword: (payload: { name: string; description?: string; intervalMinutes?: number }) =>
    request<HotKeyword>('/api/hot/keywords', {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify(payload),
    }),
  updateKeyword: (id: string, payload: { enabled?: boolean; description?: string; intervalMinutes?: number }) =>
    request<HotKeyword>(`/api/hot/keywords/${id}`, {
      method: 'PATCH',
      headers: jsonHeaders,
      body: JSON.stringify(payload),
    }),
  keywords: () => request<HotKeyword[]>('/api/hot/keywords'),
  runKeyword: (id: string) =>
    request(`/api/hot/keywords/${id}/run`, {
      method: 'POST',
    }),
  hotItems: (keyword?: string) =>
    request<HotItem[]>(`/api/hot/items?limit=50${keyword ? `&keyword=${encodeURIComponent(keyword)}` : ''}`),
  createHotReport: (keyword?: string) =>
    request<Report>('/api/reports/hot', {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({ keyword, days: 7 }),
    }),
  reports: () => request<Report[]>('/api/reports'),
  status: () => request<SystemStatus>('/api/system/status'),
  pgvectorSmoke: () => request<PgvectorSmokeResult[]>('/api/system/pgvector-smoke', { method: 'POST' }),
}

export function streamChat(sessionId: string, message: string, onChunk: (chunk: string) => void, onDone: () => void) {
  const source = new EventSource(apiUrl(`/api/chat/stream?sessionId=${sessionId}&message=${encodeURIComponent(message)}`))
  source.onmessage = (event) => {
    onChunk(event.data)
  }
  source.onerror = () => {
    source.close()
    onDone()
  }
  return () => source.close()
}
