<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { Terminal } from '@xterm/xterm'
import { FitAddon } from '@xterm/addon-fit'
import '@xterm/xterm/css/xterm.css'

const props = defineProps<{
  sessionId?: string
  generation: number
}>()

const emit = defineEmits<{
  status: [value: string]
}>()

const host = ref<HTMLElement>()
let terminal: Terminal | undefined
let fitAddon: FitAddon | undefined
let socket: WebSocket | undefined
let resizeObserver: ResizeObserver | undefined

function websocketUrl(sessionId: string) {
  const protocol = location.protocol === 'https:' ? 'wss:' : 'ws:'
  return `${protocol}//${location.host}/ws/terminal?sessionId=${encodeURIComponent(sessionId)}`
}

function connect() {
  disconnect()
  if (!host.value) return

  terminal = new Terminal({
    cursorBlink: true,
    convertEol: false,
    fontFamily: "'Cascadia Code', 'JetBrains Mono', Consolas, monospace",
    fontSize: 14,
    lineHeight: 1.25,
    scrollback: 3000,
    theme: {
      background: '#0b1017',
      foreground: '#d8e3ef',
      cursor: '#55e6a5',
      selectionBackground: '#284b63',
      black: '#111827',
      green: '#55e6a5',
      brightGreen: '#7af0b7',
      blue: '#64b5f6',
    },
  })
  fitAddon = new FitAddon()
  terminal.loadAddon(fitAddon)
  terminal.open(host.value)
  fitAddon.fit()

  if (!props.sessionId) {
    terminal.writeln('\x1b[38;5;245m选择一个实验并点击「开始实验」\x1b[0m')
    emit('status', '未连接')
    return
  }

  terminal.writeln('\x1b[38;5;245m正在连接实验环境...\x1b[0m')
  emit('status', '连接中')
  socket = new WebSocket(websocketUrl(props.sessionId))

  socket.addEventListener('message', (event) => {
    const message = JSON.parse(event.data) as { type: string; data: string }
    if (message.type === 'output') terminal?.write(message.data)
    if (message.type === 'status') emit('status', '已连接')
    if (message.type === 'error') {
      terminal?.writeln(`\r\n\x1b[31m${message.data}\x1b[0m`)
      emit('status', '连接异常')
    }
    if (message.type === 'exit') emit('status', '已断开')
  })
  socket.addEventListener('close', () => emit('status', '已断开'))
  socket.addEventListener('error', () => emit('status', '连接异常'))

  terminal.onData((data) => {
    if (socket?.readyState === WebSocket.OPEN) {
      socket.send(JSON.stringify({ type: 'input', data }))
    }
  })

  resizeObserver = new ResizeObserver(() => fitAddon?.fit())
  resizeObserver.observe(host.value)
  setTimeout(() => {
    fitAddon?.fit()
    terminal?.focus()
  }, 50)
}

function disconnect() {
  resizeObserver?.disconnect()
  resizeObserver = undefined
  socket?.close()
  socket = undefined
  terminal?.dispose()
  terminal = undefined
  if (host.value) host.value.innerHTML = ''
}

watch(() => [props.sessionId, props.generation], connect)
onMounted(connect)
onBeforeUnmount(disconnect)
</script>

<template>
  <div ref="host" class="terminal-host" />
</template>

