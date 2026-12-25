// Desactiva la facturación del proyecto cuando el gasto del mes llega al presupuesto (decisión 0003).
const PERMISSION = 'resourcemanager.projects.deleteBillingAssignment'

/** `call(method, url, body)` llama a la API de Google y devuelve la respuesta, o falla. */
export async function review(message, project, call, log = console.log) {
  const { costAmount: cost, budgetAmount: budget } = message
  if (!Number.isFinite(cost) || !Number.isFinite(budget) || budget <= 0) {
    log(`Aviso sin montos válidos: no se hace nada. ${JSON.stringify(message)}`)
    return 'invalid'
  }
  if (cost < budget) {
    // En cada aviso se comprueba que el corte podría hacerse, para enterarse antes de necesitarlo.
    const { permissions = [] } = await call(
      'POST',
      `https://cloudresourcemanager.googleapis.com/v3/projects/${project}:testIamPermissions`,
      { permissions: [PERMISSION] },
    )
    if (!permissions.includes(PERMISSION)) throw new Error('El corte no tiene permiso para desactivar la facturación')
    log(`Gasto ${cost} de ${budget}: no se corta. El permiso para cortar está.`)
    return 'ok'
  }
  log(`Gasto ${cost} de ${budget}: se desactiva la facturación de ${project}.`)
  await call('PUT', `https://cloudbilling.googleapis.com/v1/projects/${project}/billingInfo`, { billingAccountName: '' })
  return 'cut'
}
