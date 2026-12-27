<script setup lang="ts">
// Who the orders of a proposal are for, asked once for all of them: only what their types need.

import { LocateFixedIcon } from '@lucide/vue'

import { Button } from '@/components/ui/button'
import { Field, FieldDescription, FieldError, FieldGroup, FieldLabel } from '@/components/ui/field'
import { Input } from '@/components/ui/input'
import { Spinner } from '@/components/ui/spinner'
import type { ContactErrors, ContactForm } from '@/utils/contact'

defineProps<{
  delivery: boolean
  takeaway: boolean
  errors: ContactErrors
  locating: boolean
}>()
const contact = defineModel<ContactForm>({ required: true })
const emit = defineEmits<{ locate: [] }>()
</script>

<template>
  <FieldGroup>
    <template v-if="delivery">
      <Field :data-invalid="!!errors.lat || undefined">
        <FieldLabel for="contact-lat">Your position</FieldLabel>
        <FieldDescription>Needed to check that a driver can reach you at the time you pick.</FieldDescription>
        <div class="grid gap-3 sm:grid-cols-[1fr_1fr_auto]">
          <Input
            id="contact-lat"
            v-model="contact.lat"
            class="h-10"
            inputmode="decimal"
            placeholder="Latitude"
            aria-label="Latitude"
            :aria-invalid="!!errors.lat || undefined"
          />
          <Input
            id="contact-lng"
            v-model="contact.lng"
            class="h-10"
            inputmode="decimal"
            placeholder="Longitude"
            aria-label="Longitude"
            :aria-invalid="!!errors.lat || undefined"
          />
          <Button type="button" variant="outline" class="h-10" :disabled="locating" @click="emit('locate')">
            <Spinner v-if="locating" data-icon="inline-start" />
            <LocateFixedIcon v-else data-icon="inline-start" />
            Use my position
          </Button>
        </div>
        <FieldError v-if="errors.lat">{{ errors.lat }}</FieldError>
      </Field>
      <Field :data-invalid="!!errors.deliveryAddress || undefined">
        <FieldLabel for="contact-address">Delivery address</FieldLabel>
        <Input
          id="contact-address"
          v-model="contact.deliveryAddress"
          class="h-10"
          autocomplete="street-address"
          placeholder="Via Roma 1, Cesena"
          required
          :aria-invalid="!!errors.deliveryAddress || undefined"
        />
        <FieldError v-if="errors.deliveryAddress">{{ errors.deliveryAddress }}</FieldError>
      </Field>
      <div class="grid gap-6 sm:grid-cols-2">
        <Field :data-invalid="!!errors.bellName || undefined">
          <FieldLabel for="contact-bell">Name on the doorbell</FieldLabel>
          <Input
            id="contact-bell"
            v-model="contact.bellName"
            class="h-10"
            autocomplete="family-name"
            required
            :aria-invalid="!!errors.bellName || undefined"
          />
          <FieldError v-if="errors.bellName">{{ errors.bellName }}</FieldError>
        </Field>
        <Field :data-invalid="!!errors.customerPhone || undefined">
          <FieldLabel for="contact-phone">Phone</FieldLabel>
          <Input
            id="contact-phone"
            v-model="contact.customerPhone"
            class="h-10"
            type="tel"
            autocomplete="tel"
            inputmode="tel"
            placeholder="+39 333 1234567"
            required
            :aria-invalid="!!errors.customerPhone || undefined"
          />
          <FieldError v-if="errors.customerPhone">{{ errors.customerPhone }}</FieldError>
        </Field>
      </div>
    </template>
    <Field v-if="takeaway" :data-invalid="!!errors.customerName || undefined">
      <FieldLabel for="contact-name">Name for pickup</FieldLabel>
      <Input
        id="contact-name"
        v-model="contact.customerName"
        class="h-10"
        autocomplete="name"
        required
        :aria-invalid="!!errors.customerName || undefined"
      />
      <FieldError v-if="errors.customerName">{{ errors.customerName }}</FieldError>
    </Field>
  </FieldGroup>
</template>
