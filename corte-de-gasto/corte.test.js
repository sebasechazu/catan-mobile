import assert from 'node:assert/strict'
import { test } from 'node:test'
import { review } from './corte.js'

const run = async (message, permissions = ['resourcemanager.projects.deleteBillingAssignment']) => {
  const calls = []
  const call = async (method, url, body) => {
    calls.push({ method, url, body })
    return { permissions }
  }
  return { result: await review(message, 'p', call, () => {}), calls }
}

test('por debajo del presupuesto no corta', async () => {
  for (const costAmount of [0, 1, 4.99]) {
    const { result, calls } = await run({ costAmount, budgetAmount: 5 })
    assert.equal(result, 'ok')
    assert.deepEqual(calls.map((c) => c.method), ['POST'])
  }
})

test('al llegar al presupuesto desvincula la facturación', async () => {
  for (const costAmount of [5, 7.2]) {
    const { result, calls } = await run({ costAmount, budgetAmount: 5 })
    assert.equal(result, 'cut')
    assert.deepEqual(calls, [
      { method: 'PUT', url: 'https://cloudbilling.googleapis.com/v1/projects/p/billingInfo', body: { billingAccountName: '' } },
    ])
  }
})

test('un aviso sin montos no corta', async () => {
  for (const message of [{}, { costAmount: 9 }, { costAmount: '9', budgetAmount: 5 }, { costAmount: 1, budgetAmount: 0 }]) {
    const { result, calls } = await run(message)
    assert.equal(result, 'invalid')
    assert.equal(calls.length, 0)
  }
})

test('avisa si le falta el permiso', async () => {
  await assert.rejects(run({ costAmount: 1, budgetAmount: 5 }, []), /permiso/)
})
