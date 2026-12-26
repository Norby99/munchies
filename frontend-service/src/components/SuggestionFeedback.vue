<script setup lang="ts">
// Thumbs up or down on one suggested dish. A choice shows only once it is saved, and can be changed
// but not withdrawn (the API only keeps the latest one).

import { ref } from 'vue'
import { ThumbsDownIcon, ThumbsUpIcon } from '@lucide/vue'

import { Button } from '@/components/ui/button'
import * as suggestionsApi from '@/api/suggestions'
import type { FeedbackSignal } from '@/api/suggestions'

const props = defineProps<{ suggestionId: string; itemId: string; itemName: string }>()
const given = defineModel<FeedbackSignal | null>({ required: true })

const saving = ref(false)
const failed = ref(false)

const choices = [
  { signal: 'ACCEPTED', label: 'Good suggestion', icon: ThumbsUpIcon },
  { signal: 'REJECTED', label: 'Bad suggestion', icon: ThumbsDownIcon },
] as const

async function give(signal: FeedbackSignal): Promise<void> {
  if (saving.value || given.value === signal) return
  saving.value = true
  failed.value = false
  try {
    await suggestionsApi.sendFeedback(props.suggestionId, props.itemId, signal)
    given.value = signal
  } catch {
    failed.value = true
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="flex shrink-0 items-center gap-1">
    <span v-if="failed" class="text-xs text-destructive" role="alert">Not saved, try again</span>
    <Button
      v-for="choice in choices"
      :key="choice.signal"
      type="button"
      :variant="given === choice.signal ? 'default' : 'ghost'"
      size="icon-sm"
      :aria-label="`${choice.label}: ${itemName}`"
      :aria-pressed="given === choice.signal"
      @click="give(choice.signal)"
    >
      <component :is="choice.icon" />
    </Button>
  </div>
</template>
