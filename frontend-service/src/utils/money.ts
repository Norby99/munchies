// Money is always a decimal string on the wire — never a float. Format for
// display with Intl.NumberFormat; never do float arithmetic before display.

const formatter = new Intl.NumberFormat('it-IT', { style: 'currency', currency: 'EUR' })

export function formatEUR(decimalString: string): string {
  return formatter.format(Number(decimalString))
}

export function addDecimalStrings(a: string, b: string): string {
  return (Number(a) + Number(b)).toFixed(2)
}

export function multiplyDecimalString(decimalString: string, quantity: number): string {
  return (Number(decimalString) * quantity).toFixed(2)
}

// Orders carry integer euro cents (OrderDto.totalCents, OrderItemDto.unitPriceCents), set by
// order-service from the menu prices.
export function formatCents(cents: number): string {
  return formatter.format(cents / 100)
}

// Euro typed by hand ("12", "12,5", "12.50") as integer cents, without going through a float; null if
// it is not an amount.
export function parseEuroCents(text: string): number | null {
  const match = /^(\d{1,6})(?:[.,](\d{1,2}))?$/.exec(text.trim())
  if (!match) return null
  return Number(match[1]) * 100 + Number((match[2] ?? '').padEnd(2, '0'))
}
