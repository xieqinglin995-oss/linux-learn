import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { createRequire } from 'node:module'

const base = process.env.ACCEPTANCE_URL || 'http://127.0.0.1:8080'
const results = []
const timings = []
const sessions = new Set()
const sleep = (ms) => new Promise(resolve => setTimeout(resolve, ms))
const docker = (...args) => execFileSync('docker', args, { encoding: 'utf8', timeout: 30000, windowsHide: true }).trim()
async function request(path, method = 'GET', expected = 200) {
  const started = performance.now()
  const response = await fetch(base + path, { method, signal: AbortSignal.timeout(30000) })
  const text = await response.text()
  assert.equal(response.status, expected, `${method} ${path}: ${response.status} ${text}`)
  timings.push({ path, method, milliseconds: Math.round(performance.now() - started) })
  return text ? JSON.parse(text) : undefined
}
async function test(name, action) {
  const start = performance.now()
  await action()
  const result = { name, passed: true, milliseconds: Math.round(performance.now() - start) }
  results.push(result)
  console.log(JSON.stringify(result))
}
async function start(lab) {
  const session = await request(`/api/labs/${lab}/sessions`, 'POST')
  sessions.add(session.id)
  assert.equal(session.status, 'RUNNING')
  return session
}
async function ready() {
  const deadline = Date.now() + 120000
  while (Date.now() < deadline) {
    try {
      if ((await request('/actuator/health')).status === 'UP') return
    } catch { /* Service is restarting. */ }
    await sleep(1000)
  }
  throw new Error('platform did not become healthy after restart')
}
function container(id) {
  const ids = docker('ps', '-aq', '--filter', `label=linux-learn.session-id=${id}`).split(/\s+/).filter(Boolean)
  assert.equal(ids.length, 1, `session ${id} must have exactly one container`)
  return ids[0]
}
async function terminal(id) {
  const socket = new WebSocket(`${base.replace(/^http/, 'ws')}/ws/terminal?sessionId=${id}`)
  const messages = []
  let output = ''
  socket.addEventListener('message', event => {
    const message = JSON.parse(event.data)
    messages.push(message)
    if (message.type === 'output') output += message.data
  })
  async function until(predicate, label) {
    const deadline = Date.now() + 15000
    while (Date.now() < deadline) {
      if (predicate()) return
      assert(!messages.some(m => m.type === 'error'), JSON.stringify(messages))
      await sleep(50)
    }
    throw new Error(`terminal timeout: ${label}: ${output}`)
  }
  await until(() => messages.some(m => m.type === 'status' && m.data === 'connected'), 'connected')
  await until(() => output.includes('student@linux-lab'), 'bash prompt')
  return {
    async command(command) {
      const marker = `ACCEPT_${Date.now()}_${Math.random().toString(36).slice(2)}`
      output = ''
      // Split the marker in the input so terminal echo cannot produce a false positive.
      const split = Math.floor(marker.length / 2)
      socket.send(JSON.stringify({ type: 'input', data: `${command}; printf '\\n%s%s\\n' '${marker.slice(0, split)}' '${marker.slice(split)}'\r` }))
      await until(() => output.includes(marker), command)
      return output
    },
    async interrupt() {
      socket.send(JSON.stringify({ type: 'input', data: 'sleep 30\r' }))
      await sleep(300)
      socket.send(JSON.stringify({ type: 'input', data: '\u0003' }))
      await sleep(100)
    },
    close() { socket.close() },
  }
}

try {
  await test('health, course catalog and HTML entrypoint', async () => {
    assert.equal((await request('/actuator/health')).status, 'UP')
    const courses = await request('/api/courses')
    assert.equal(courses.length, 7)
    assert.equal(courses[0].labs.length, 20)
    assert.equal(courses.reduce((total, course) => total + course.labs.length, 0), 80)
    const html = await fetch(base).then(r => r.text())
    assert(html.includes('id="app"') && html.includes('/assets/'))
  })
  await test('unknown lab and session return structured 404', async () => {
    assert((await request('/api/labs/not-a-lab/sessions', 'POST', 404)).message)
    assert((await request('/api/sessions/00000000-0000-0000-0000-000000000000', 'GET', 404)).message)
  })
  const labs = [
    ['directory-permission', 'mkdir -p /workspace/project && chmod 750 /workspace/project', 'mkdir -p /workspace/project && chmod 777 /workspace/project'],
    ['file-content', "printf 'APP_ENV=practice\\n' > /workspace/app.env", "printf 'APP_ENV=production\\n' > /workspace/app.env"],
    ['shell-pipeline', 'grep ERROR /workspace/app.log > /workspace/errors.log', "printf 'ERROR fake-one\\nERROR fake-two\\n' > /workspace/errors.log"],
    ['file-copy', 'mkdir -p /workspace/backup/logs && cp /workspace/app.log /workspace/backup/logs/app.log.bak', 'mkdir -p /workspace/backup/logs'],
    ['move-rename', 'mkdir -p /workspace/docs && printf x > /workspace/readme.txt && mv /workspace/readme.txt /workspace/docs/README.txt', 'mkdir -p /workspace/docs && printf x > /workspace/readme.txt'],
    ['symlink', 'ln -sf app.log /workspace/log-link', 'ln -s access.log /workspace/log-link'],
    ['grep-count', 'grep -c ERROR /workspace/app.log > /workspace/error-count.txt', 'echo 3 > /workspace/error-count.txt'],
    ['sed-replace', "sed 's/ERROR/CRITICAL/g' /workspace/app.log > /workspace/app-critical.log", "sed 's/ERROR/WARN/g' /workspace/app.log > /workspace/app-critical.log"],
    ['cut-fields', 'cut -d, -f3 /workspace/users.csv | tail -n +2 | sort -u > /workspace/departments.txt', 'cut -d, -f3 /workspace/users.csv > /workspace/departments.txt'],
    ['awk-analyze', "awk '{cnt[$1]++} END {for (ip in cnt) print ip, cnt[ip]}' /workspace/access.log | sort > /workspace/ip-count.txt", "awk '{cnt[$1]++} END {for (ip in cnt) print ip, cnt[ip]}' /workspace/access.log > /workspace/ip-count.txt"],
    ['sort-uniq', "awk '{print $9}' /workspace/access.log | sort -n -u > /workspace/status-codes.txt", "awk '{print $9}' /workspace/access.log > /workspace/status-codes.txt"],
    ['wc-usage', 'wc -l < /workspace/access.log > /workspace/line-count.txt', 'wc -l /workspace/access.log > /workspace/line-count.txt'],
    ['chmod-executable', "printf '#!/bin/bash\\necho hello linux\\n' > /workspace/hello.sh && chmod 755 /workspace/hello.sh", "printf '#!/bin/bash\\necho hello linux\\n' > /workspace/hello.sh && chmod 644 /workspace/hello.sh"],
    ['process-background', '(nohup sleep 300 > /dev/null 2>&1 &)', 'true'],
    ['tar-archive', 'cd /workspace && tar -czf logs.tar.gz app.log access.log', 'cd /workspace && tar -czf logs.tar.gz app.log'],
    ['incident-error-count', 'grep -c ERROR /workspace/incident/service.log > /workspace/incident/error-count.txt', 'echo 1 > /workspace/incident/error-count.txt'],
    ['csv-filter', "awk -F, '$4 == \"paid\" {print $1}' /workspace/data/orders.csv > /workspace/db/paid-orders.txt", 'echo 1001 > /workspace/db/paid-orders.txt'],
    ['dns-report', "printf '%s\\n' '- A 记录: app.internal -> 10.0.0.5' '- nameserver: 1.1.1.1' > /workspace/dns/records.md", "printf '%s\\n' '- A 记录: wrong' > /workspace/dns/records.md"],
    ['pod-basic', "printf 'apiVersion: v1\\nkind: Pod\\nmetadata:\\n  name: web\\nspec:\\n  containers:\\n    - name: web\\n      image: nginx\\n' > /workspace/pod.yaml", "printf 'kind: Service\\n' > /workspace/pod.yaml"],
  ]
  for (const [lab, solution, wrongSolution] of labs) {
    await test(`${lab}: isolated container, interactive bash, fail/pass/reset/terminate`, async () => {
      const session = await start(lab)
      const id = container(session.id)
      const info = JSON.parse(docker('inspect', id))[0]
      assert.equal(info.Config.User, 'student')
      assert.equal(info.HostConfig.NetworkMode, 'none')
      assert.equal(info.HostConfig.Memory, 256 * 1024 * 1024)
      assert.equal(info.HostConfig.NanoCpus, 500000000)
      assert.equal(info.HostConfig.PidsLimit, 128)
      assert.equal(info.HostConfig.Privileged, false)
      assert(info.HostConfig.SecurityOpt.includes('no-new-privileges:true'))
      assert.equal(info.Mounts.length, 0)
      assert.equal((await request(`/api/sessions/${session.id}/check`, 'POST')).passed, false)
      let shell = await terminal(session.id)
      await shell.interrupt()
      const output = await shell.command('pwd && id && ls -la && cat /workspace/app.log')
      assert(output.includes('/workspace') && output.includes('uid=1000(student)'))
      await shell.command(wrongSolution)
      assert.equal((await request(`/api/sessions/${session.id}/check`, 'POST')).passed, false, `${lab} must reject wrong content or permissions`)
      await shell.command(solution)
      const check = await request(`/api/sessions/${session.id}/check`, 'POST')
      assert.equal(check.passed, true)
      assert(check.tasks.every(task => task.checks.every(item => item.passed)))
      assert.equal((await request(`/api/sessions/${session.id}`)).status, 'PASSED')
      shell.close()
      const reset = await request(`/api/sessions/${session.id}/reset`, 'POST')
      assert.equal(reset.status, 'RUNNING')
      assert.notEqual(container(session.id), id)
      assert.equal((await request(`/api/sessions/${session.id}/check`, 'POST')).passed, false)
      shell = await terminal(session.id)
      await shell.command(solution)
      assert.equal((await request(`/api/sessions/${session.id}/check`, 'POST')).passed, true)
      shell.close()
      await request(`/api/sessions/${session.id}`, 'DELETE', 204)
      sessions.delete(session.id)
      assert.equal(docker('ps', '-aq', '--filter', `label=linux-learn.session-id=${session.id}`), '')
      assert.equal((await request(`/api/sessions/${session.id}`)).status, 'TERMINATED')
      await request(`/api/sessions/${session.id}/check`, 'POST', 409)
      await request(`/api/sessions/${session.id}/reset`, 'POST', 409)
    })
  }
  await test('concurrent sessions do not share workspace files', async () => {
    const first = await start('file-content')
    const second = await start('file-content')
    assert.notEqual(container(first.id), container(second.id))
    const shell = await terminal(first.id)
    await shell.command('echo private > /workspace/isolation-marker')
    shell.close()
    docker('exec', container(second.id), 'test', '!', '-e', '/workspace/isolation-marker')
    for (const session of [first, second]) {
      await request(`/api/sessions/${session.id}`, 'DELETE', 204)
      sessions.delete(session.id)
    }
  })
  if (process.argv.includes('--browser')) {
    await test('real browser: navigation, terminal input, feedback, reset, end and refresh', async () => {
      const require = createRequire(import.meta.url)
      const playwright = require(process.env.PLAYWRIGHT_MODULE || 'playwright')
      const browser = await playwright.chromium.launch({ headless: true, ...(process.env.BROWSER_CHANNEL ? { channel: process.env.BROWSER_CHANNEL } : {}) })
      try {
        const page = await browser.newPage({ viewport: { width: 1440, height: 900 } })
        const errors = []
        page.on('pageerror', error => errors.push(error.message))
        page.on('dialog', dialog => dialog.accept())
        page.on('response', async response => {
          if (response.request().method() === 'POST' && /\/api\/labs\/[^/]+\/sessions$/.test(response.url()) && response.ok()) {
            sessions.add((await response.json()).id)
          }
        })
        await page.goto(base)
        await page.getByRole('heading', { name: '目录与权限', exact: true }).waitFor()
        assert.equal(await page.locator('.lab-link').count(), 80)
        await page.getByRole('button', { name: '开始实验', exact: true }).click()
        await page.locator('.status-pill.online').waitFor()
        await page.getByRole('button', { name: '验证任务', exact: true }).click()
        await page.locator('.check-title').filter({ hasText: '还差一点' }).waitFor()
        await page.locator('.xterm-helper-textarea').pressSequentially('mkdir -p project && chmod 750 project')
        await page.locator('.xterm-helper-textarea').press('Enter')
        await sleep(500)
        await page.getByRole('button', { name: '验证任务', exact: true }).click()
        await page.locator('.check-title').filter({ hasText: '实验完成' }).waitFor()
        await page.setViewportSize({ width: 1280, height: 720 })
        await sleep(300)
        assert(await page.evaluate(() => document.documentElement.scrollHeight <= window.innerHeight + 2), 'terminal resize must not expand desktop page height')
        await page.setViewportSize({ width: 1440, height: 900 })
        await sleep(300)
        assert(await page.evaluate(() => document.documentElement.scrollHeight <= window.innerHeight + 2), 'desktop page must fit viewport after terminal output')
        await page.screenshot({ path: 'docs/acceptance-desktop.png', fullPage: true })
        await page.getByRole('button', { name: '重置', exact: true }).click()
        await page.locator('.status-pill.online').waitFor()
        await page.getByRole('button', { name: '验证任务', exact: true }).click()
        await page.locator('.check-title').filter({ hasText: '还差一点' }).waitFor()
        await page.locator('.lab-link', { hasText: '创建配置文件' }).click()
        await page.getByRole('heading', { name: '创建配置文件', exact: true }).waitFor()
        await page.getByRole('button', { name: '开始实验', exact: true }).click()
        await page.locator('.status-pill.online').waitFor()
        await page.getByRole('button', { name: '结束', exact: true }).click()
        await page.getByRole('button', { name: '开始实验', exact: true }).waitFor()
        await page.reload()
        await page.getByRole('heading', { name: '目录与权限', exact: true }).waitFor()
        await page.locator('.lab-link', { hasText: '管道与文本过滤' }).click()
        await page.getByRole('heading', { name: '管道与文本过滤', exact: true }).waitFor()
        await page.getByRole('button', { name: '开始实验', exact: true }).click()
        await page.locator('.status-pill.online').waitFor()
        await page.getByRole('button', { name: '结束', exact: true }).click()
        await page.getByRole('button', { name: '开始实验', exact: true }).waitFor()
        assert.deepEqual(errors, [])
      } finally { await browser.close() }
    })
  }
  if (process.argv.includes('--lifecycle')) {
    await test('expired session is rejected and automatically collected', async () => {
      const session = await start('file-content')
      docker('compose', 'exec', '-T', 'postgres', 'psql', '-U', 'linux_learn', '-d', 'linux_learn', '-c',
        `UPDATE lab_session SET expires_at = NOW() - INTERVAL '1 minute' WHERE id = '${session.id}';`)
      await request(`/api/sessions/${session.id}/check`, 'POST', 409)
      const deadline = Date.now() + 75000
      while (Date.now() < deadline && docker('ps', '-aq', '--filter', `label=linux-learn.session-id=${session.id}`)) await sleep(1000)
      assert.equal(docker('ps', '-aq', '--filter', `label=linux-learn.session-id=${session.id}`), '')
      assert.equal((await request(`/api/sessions/${session.id}`)).status, 'TERMINATED')
      sessions.delete(session.id)
    })
    await test('Compose stop reclaims experiments and restart preserves database', async () => {
      const session = await start('directory-permission')
      docker('compose', 'stop')
      assert.equal(docker('ps', '-aq', '--filter', `label=linux-learn.session-id=${session.id}`), '')
      docker('compose', 'start')
      await ready()
      assert.equal((await request(`/api/sessions/${session.id}`)).status, 'TERMINATED')
      sessions.delete(session.id)
    })
  }
  const maxTime = predicate => Math.max(0, ...timings.filter(predicate).map(item => item.milliseconds))
  console.log(JSON.stringify({ passed: true, results, apiTimings: {
    startMaxMs: maxTime(item => item.method === 'POST' && item.path.startsWith('/api/labs/')),
    checkMaxMs: maxTime(item => item.path.endsWith('/check')),
    readMaxMs: maxTime(item => item.method === 'GET'),
  } }, null, 2))
} finally {
  for (const id of sessions) await request(`/api/sessions/${id}`, 'DELETE', 204).catch(console.error)
}
