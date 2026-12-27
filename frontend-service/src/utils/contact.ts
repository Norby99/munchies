// How to reach a customer about an order, and the rules each order type sets on it. Shared by the
// checkout and the assistant.

import type { GeoPoint } from '@/api/schedule'

export interface ContactForm {
  deliveryAddress: string
  bellName: string
  customerPhone: string
  /** Given at pickup. */
  customerName: string
  // Kept as strings: an empty field must stay empty, not become 0.
  lat: string
  lng: string
}

export type ContactErrors = Partial<Record<keyof ContactForm, string>>

/** The position, once both coordinates are valid. */
export function positionOf({ lat: latText, lng: lngText }: Pick<ContactForm, 'lat' | 'lng'>): GeoPoint | null {
  if (latText.trim() === '' || lngText.trim() === '') return null
  const lat = Number(latText)
  const lng = Number(lngText)
  if (!Number.isFinite(lat) || !Number.isFinite(lng) || Math.abs(lat) > 90 || Math.abs(lng) > 180) return null
  return { lat, lng }
}

export function deliveryErrors(form: ContactForm): ContactErrors {
  const errors: ContactErrors = {}
  if (!positionOf(form)) errors.lat = 'Share your position or enter valid coordinates.'
  if (!form.deliveryAddress.trim()) errors.deliveryAddress = 'Enter the delivery address.'
  if (!form.bellName.trim()) errors.bellName = 'Enter the name on the doorbell.'
  if (!/^\+?[0-9 ]{6,20}$/.test(form.customerPhone.trim())) {
    errors.customerPhone = 'Enter a valid phone number (digits, optional leading +).'
  }
  return errors
}

export function takeawayErrors(form: ContactForm): ContactErrors {
  return form.customerName.trim() ? {} : { customerName: 'Enter the name to give at pickup.' }
}
