export interface CheckDefinition {
  type: string
  label: string
  path?: string
  expected?: string
}

export interface LabTask {
  id: string
  title: string
  description: string
  hint: string
  answer: string
  checks: CheckDefinition[]
}

export interface Lab {
  id: string
  title: string
  description: string
  difficulty: string
  estimatedMinutes: number
  timeoutSeconds: number
  tasks: LabTask[]
}

export interface Course {
  id: string
  title: string
  description: string
  labs: Lab[]
}

export interface LabSession {
  id: string
  labId: string
  status: string
  createdAt: string
  expiresAt: string
}

export interface CheckItemResult {
  label: string
  passed: boolean
  expected?: string
  actual?: string
}

export interface TaskCheckResult {
  taskId: string
  title: string
  passed: boolean
  checks: CheckItemResult[]
}

export interface LabCheckResult {
  passed: boolean
  tasks: TaskCheckResult[]
}

async function request<T>(url: string, init?: RequestInit): Promise<T> {
  const response = await fetch(url, {
    headers: { 'Content-Type': 'application/json' },
    ...init,
  })
  if (!response.ok) {
    const body = await response.json().catch(() => ({ message: response.statusText }))
    throw new Error(body.message || `请求失败 (${response.status})`)
  }
  if (response.status === 204) return undefined as T
  return response.json() as Promise<T>
}

export const api = {
  courses: () => request<Course[]>('/api/courses'),
  start: (labId: string) => request<LabSession>(`/api/labs/${labId}/sessions`, { method: 'POST' }),
  check: (sessionId: string) => request<LabCheckResult>(`/api/sessions/${sessionId}/check`, { method: 'POST' }),
  reset: (sessionId: string) => request<LabSession>(`/api/sessions/${sessionId}/reset`, { method: 'POST' }),
  terminate: (sessionId: string) => request<void>(`/api/sessions/${sessionId}`, { method: 'DELETE' }),
}

