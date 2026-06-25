export type ChatSession = {
  id: string
  title: string
  createdAt: string
  updatedAt: string
}

export type ChatMessage = {
  id: string
  sessionId: string
  role: 'user' | 'assistant' | 'tool'
  content: string
  metadata: string
  createdAt: string
}

export type HotKeyword = {
  id: string
  name: string
  description: string
  enabled: boolean
  intervalMinutes: number
  sources: string
  createdAt: string
  updatedAt: string
}

export type HotItem = {
  id: string
  keywordId: string
  source: string
  title: string
  url: string
  rawContent: string
  publishedAt?: string
  collectedAt: string
  relevanceScore: number
  importanceScore: number
  credibilityScore: number
  summary: string
  reason: string
}

export type Report = {
  id: string
  title: string
  markdown: string
  createdAt: string
}

export type SystemStatus = {
  deepseekConfigured: boolean
  model: string
  databaseReachable: boolean
  pgvectorReady: boolean
  storageRoot: string
}

export type PgvectorSmokeResult = {
  id: string
  title: string
  distance: number
}

