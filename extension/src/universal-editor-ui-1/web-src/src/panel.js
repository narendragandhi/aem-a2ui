import { attach } from '@adobe/uix-guest'

const EXTENSION_ID = 'aem-a2ui'
const AI_CLIENT_URL = process.env.AI_CLIENT_URL || 'http://localhost:5173'

const relay = new BroadcastChannel('aem-a2ui-events')

/**
 *
 */
async function init () {
  const loading = document.getElementById('loading')
  const errorEl = document.getElementById('error')
  const frame = document.getElementById('assistantFrame')

  try {
    await attach({ id: EXTENSION_ID })
    const assistantUrl = new URL(AI_CLIENT_URL)
    assistantUrl.searchParams.set('campaign', '1')
    let loaded = false
    let latest
    const sendContext = () => {
      if (loaded && latest) frame.contentWindow.postMessage(latest, assistantUrl.origin)
    }
    relay.onmessage = ({ data }) => {
      if (!data?.eventName) return
      latest = { type: 'ue-event', eventName: data.eventName, data: data.data }
      sendContext()
    }
    frame.onload = () => {
      loaded = true
      sendContext()
    }
    frame.src = assistantUrl.href
    frame.style.display = 'block'
    loading.style.display = 'none'
  } catch (err) {
    loading.style.display = 'none'
    errorEl.style.display = 'flex'
    errorEl.textContent = `Failed to connect: ${err.message}`
  }
}

init()
