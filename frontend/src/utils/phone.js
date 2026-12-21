export function phoneDigits(value) {
  return String(value ?? '').replace(/\D/g, '').slice(0, 11)
}

export function formatPhone(value) {
  const digits = phoneDigits(value)
  if (digits.length <= 3) return digits
  if (digits.length <= 7) return `${digits.slice(0, 3)} ${digits.slice(3)}`
  return `${digits.slice(0, 3)} ${digits.slice(3, 7)} ${digits.slice(7)}`
}

export function isCompletePhone(value) {
  return /^\d{11}$/.test(phoneDigits(value))
}
