import request from './request'

export const DEFAULT_CREDIT = 5.0

const creditCache = new Map()

export function creditOf(userId) {
  const id = Number(userId)
  return creditCache.has(id) ? creditCache.get(id) : DEFAULT_CREDIT
}

export function creditColor(score) {
  const value = Number(score)
  if (value >= 4.5) return 'success'
  if (value >= 3.5) return 'warning'
  return 'danger'
}

export async function fetchCredit(userId) {
  const id = Number(userId)
  if (!id) return DEFAULT_CREDIT

  try {
    const data = await request.get(`/user/${id}/credit`)
    const score = Number(data && data.creditScore)
    const value = Number.isFinite(score) ? score : DEFAULT_CREDIT
    creditCache.set(id, value)
    return value
  } catch (error) {
    return creditOf(id)
  }
}

export async function fetchCredits(userIds) {
  const ids = [...new Set((userIds || []).map(Number).filter(id => Number.isFinite(id) && id > 0))]
  return Promise.all(ids.map(id => fetchCredit(id)))
}

export function clearCreditCache(userId) {
  if (userId === undefined || userId === null) {
    creditCache.clear()
    return
  }
  creditCache.delete(Number(userId))
}
