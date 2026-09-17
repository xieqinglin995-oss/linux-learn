<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import TerminalPanel from './components/TerminalPanel.vue'
import { api, type Course, type Lab, type LabCheckResult, type LabSession } from './services/api'

const courses = ref<Course[]>([])
const selectedLab = ref<Lab>()
const session = ref<LabSession>()
const checkResult = ref<LabCheckResult>()
const busy = ref(false)
const error = ref('')
const terminalStatus = ref('未连接')
const terminalGeneration = ref(0)
const expandedTracks = ref<Record<string, boolean>>({})
const startedAt = ref<number>()
const nowTick = ref(Date.now())
let tickHandle: number | undefined

const difficultyOrder = ['入门', '基础', '进阶', '挑战']

interface DifficultyGroup {
  difficulty: string
  labs: Lab[]
}

function isExpanded(courseId: string) {
  return expandedTracks.value[courseId] === true
}

function toggleTrack(courseId: string) {
  expandedTracks.value = { ...expandedTracks.value, [courseId]: !isExpanded(courseId) }
}

function groupsOf(course: Course): DifficultyGroup[] {
  const buckets = new Map<string, Lab[]>()
  for (const lab of course.labs) {
    const key = lab.difficulty || '未分类'
    const list = buckets.get(key)
    if (list) list.push(lab)
    else buckets.set(key, [lab])
  }
  const ordered = difficultyOrder.filter(name => buckets.has(name))
  const extra = [...buckets.keys()].filter(name => !difficultyOrder.includes(name))
  return [...ordered, ...extra].map(difficulty => ({ difficulty, labs: buckets.get(difficulty)! }))
}

const totalLabs = computed(() => courses.value.reduce((sum, course) => sum + course.labs.length, 0))

// 实验计时与答案解锁：用时超过推荐时间（estimatedMinutes）的一半即解锁答案。
const unlockSeconds = computed(() => Math.floor(((selectedLab.value?.estimatedMinutes ?? 0) * 60) / 2))

const elapsedSeconds = computed(() => {
  if (!session.value || startedAt.value === undefined) return 0
  return Math.max(0, Math.floor((nowTick.value - startedAt.value) / 1000))
})

const answerUnlocked = computed(
  () => session.value !== undefined && elapsedSeconds.value >= unlockSeconds.value,
)

const remainingSeconds = computed(() => Math.max(0, unlockSeconds.value - elapsedSeconds.value))

function formatDuration(total: number) {
  const minutes = Math.floor(total / 60)
  const seconds = total % 60
  return `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`
}

function startTimer() {
  stopTimer()
  startedAt.value = Date.now()
  nowTick.value = Date.now()
  tickHandle = window.setInterval(() => {
    nowTick.value = Date.now()
  }, 1000)
}

function stopTimer() {
  if (tickHandle !== undefined) {
    window.clearInterval(tickHandle)
    tickHandle = undefined
  }
}

onUnmounted(stopTimer)

onMounted(async () => {
  try {
    courses.value = await api.courses()
    if (courses.value[0]) expandedTracks.value = { [courses.value[0].id]: true }
    selectedLab.value = courses.value[0]?.labs[0]
  } catch (reason) {
    error.value = messageOf(reason)
  }
})

async function chooseLab(lab: Lab) {
  if (selectedLab.value?.id === lab.id) return
  if (session.value && !confirm('切换实验会结束当前环境，是否继续？')) return
  await endSession()
  selectedLab.value = lab
  checkResult.value = undefined
  error.value = ''
  const owner = courses.value.find(course => course.labs.some(item => item.id === lab.id))
  if (owner && !isExpanded(owner.id)) toggleTrack(owner.id)
}

async function startLab() {
  if (!selectedLab.value) return
  busy.value = true
  error.value = ''
  checkResult.value = undefined
  try {
    session.value = await api.start(selectedLab.value.id)
    terminalGeneration.value++
    startTimer()
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    busy.value = false
  }
}

async function checkLab() {
  if (!session.value) return
  busy.value = true
  error.value = ''
  try {
    checkResult.value = await api.check(session.value.id)
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    busy.value = false
  }
}

async function resetLab() {
  if (!session.value || !confirm('确认重置？当前实验中的所有修改都会丢失。')) return
  busy.value = true
  error.value = ''
  try {
    session.value = await api.reset(session.value.id)
    checkResult.value = undefined
    terminalGeneration.value++
    startTimer()
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    busy.value = false
  }
}

async function endSession() {
  if (!session.value) return
  const current = session.value
  session.value = undefined
  stopTimer()
  startedAt.value = undefined
  terminalGeneration.value++
  try {
    await api.terminate(current.id)
  } catch (reason) {
    error.value = messageOf(reason)
  }
}

function messageOf(reason: unknown) {
  return reason instanceof Error ? reason.message : String(reason)
}
</script>

<template>
  <div class="app-shell">
    <header class="topbar">
      <div class="brand">
        <span class="brand-mark">&gt;_</span>
        <div>
          <strong>Linux Lab</strong>
          <small>动手练习，而不只是阅读</small>
        </div>
      </div>
      <div class="status-pill" :class="{ online: terminalStatus === '已连接' }">
        <span />{{ terminalStatus }}
      </div>
    </header>

    <main class="workspace">
      <aside class="sidebar">
        <div class="eyebrow">LEARNING PATH</div>
        <h2>实训目录</h2>
        <p class="sidebar-hint">按技术方向选择，再沿难度逐级进阶。</p>
        <div class="sidebar-total">{{ courses.length }} 个技术方向 · {{ totalLabs }} 道题</div>
        <nav class="track-list">
          <section v-for="course in courses" :key="course.id" class="track">
            <button
              class="track-header"
              :class="{ open: isExpanded(course.id) }"
              @click="toggleTrack(course.id)"
            >
              <span class="track-chevron" aria-hidden="true">▸</span>
              <span class="track-name">{{ course.title }}</span>
              <span class="track-badge">{{ course.labs.length }}</span>
            </button>
            <div v-show="isExpanded(course.id)" class="track-body">
              <div
                v-for="group in groupsOf(course)"
                :key="group.difficulty"
                class="difficulty-group"
              >
                <div class="difficulty-label">
                  <span class="difficulty-dot" :data-level="group.difficulty" />
                  {{ group.difficulty }}
                </div>
                <button
                  v-for="lab in group.labs"
                  :key="lab.id"
                  class="lab-link"
                  :class="{ active: selectedLab?.id === lab.id }"
                  @click="chooseLab(lab)"
                >
                  <span class="lab-text">
                    <strong>{{ lab.title }}</strong>
                    <small>{{ lab.estimatedMinutes }} 分钟</small>
                  </span>
                </button>
              </div>
            </div>
          </section>
          <p v-if="!courses.length" class="sidebar-hint">正在加载课程…</p>
        </nav>
      </aside>

      <section class="content">
        <article class="lesson-panel">
          <div v-if="selectedLab">
            <div class="lesson-heading">
              <div>
                <div class="eyebrow">CURRENT LAB</div>
                <h1>{{ selectedLab.title }}</h1>
              </div>
              <span class="difficulty">{{ selectedLab.difficulty }}</span>
            </div>
            <p class="description">{{ selectedLab.description }}</p>

            <div class="lab-timer" :class="{ unlocked: answerUnlocked }">
              <span class="timer-clock">⏱ {{ formatDuration(elapsedSeconds) }}</span>
              <span class="timer-meta">推荐 {{ selectedLab.estimatedMinutes }} 分钟</span>
              <span v-if="!session" class="timer-note">开始实验后计时</span>
              <span v-else-if="answerUnlocked" class="timer-note ok">答案已解锁</span>
              <span v-else class="timer-note">
                答案将在 {{ formatDuration(unlockSeconds) }} 后解锁
              </span>
            </div>

            <div v-for="task in selectedLab.tasks" :key="task.id" class="task-card">
              <div class="task-label">任务</div>
              <h3>{{ task.title }}</h3>
              <p>{{ task.description }}</p>
              <details>
                <summary>查看提示</summary>
                <p>{{ task.hint }}</p>
              </details>
              <div v-if="!answerUnlocked" class="answer-locked">
                <span class="lock-icon">🔒</span>
                <span v-if="!session">答案已锁定 · 开始实验并累计用时后解锁</span>
                <span v-else>答案已锁定 · 还需 {{ formatDuration(remainingSeconds) }} 解锁</span>
              </div>
              <details v-else class="answer">
                <summary>查看答案</summary>
                <p class="answer-text">{{ task.answer }}</p>
              </details>
            </div>

            <div v-if="checkResult" class="check-panel" :class="{ passed: checkResult.passed }">
              <div class="check-title">
                {{ checkResult.passed ? '实验完成' : '还差一点' }}
              </div>
              <template v-for="task in checkResult.tasks" :key="task.taskId">
                <div v-for="item in task.checks" :key="item.label" class="check-row">
                  <span :class="item.passed ? 'check-ok' : 'check-fail'">
                    {{ item.passed ? '✓' : '×' }}
                  </span>
                  <div>
                    <strong>{{ item.label }}</strong>
                    <small v-if="!item.passed">当前：{{ item.actual || '不符合要求' }}</small>
                  </div>
                </div>
              </template>
            </div>

            <div v-if="error" class="error-banner">{{ error }}</div>

            <div class="actions">
              <button v-if="!session" class="button primary" :disabled="busy" @click="startLab">
                {{ busy ? '正在创建环境...' : '开始实验' }}
              </button>
              <template v-else>
                <button class="button primary" :disabled="busy" @click="checkLab">验证任务</button>
                <button class="button secondary" :disabled="busy" @click="resetLab">重置</button>
                <button class="button ghost" :disabled="busy" @click="endSession">结束</button>
              </template>
            </div>
          </div>
        </article>

        <section class="terminal-panel">
          <div class="terminal-toolbar">
            <div class="traffic-lights"><i /><i /><i /></div>
            <span>{{ session ? `session/${session.id.slice(0, 8)}` : 'terminal' }}</span>
            <span class="terminal-meta">Debian · bash</span>
          </div>
          <TerminalPanel
            :session-id="session?.id"
            :generation="terminalGeneration"
            @status="terminalStatus = $event"
          />
        </section>
      </section>
    </main>
  </div>
</template>
