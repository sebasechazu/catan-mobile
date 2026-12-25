import functions from '@google-cloud/functions-framework'
import { review } from './corte.js'

const METADATA = 'http://metadata.google.internal/computeMetadata/v1'
const metadata = async (path) =>
  (await check(await fetch(`${METADATA}/${path}`, { headers: { 'Metadata-Flavor': 'Google' } })))

async function check(response) {
  if (!response.ok) throw new Error(`${response.status} ${await response.text()}`)
  return response
}

async function call(method, url, body) {
  const { access_token: token } = await (await metadata('instance/service-accounts/default/token')).json()
  const headers = { authorization: `Bearer ${token}`, 'content-type': 'application/json' }
  return (await check(await fetch(url, { method, headers, body: JSON.stringify(body) }))).json()
}

functions.cloudEvent('corte', async (event) => {
  const project = await (await metadata('project/project-id')).text()
  let message
  try {
    message = JSON.parse(Buffer.from(event.data.message.data, 'base64').toString())
  } catch {
    console.log('Aviso que no se entiende: no se hace nada.')
    return
  }
  await review(message ?? {}, project, call)
})
