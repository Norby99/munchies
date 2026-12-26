<script setup lang="ts">
// "Suggest a dish" on the restaurant page: the customer says what they feel like, and
// suggestion-service answers with dishes of this restaurant and a reason for each. They are shown as
// on the menu, ready to add to the bag, with a thumbs up or down that improves later suggestions.
//
// The answer is kept when the dialog closes, so reopening it does not ask (and pay for) the model
// again; another restaurant starts afresh. An answer that arrives after that is dropped.

import { computed, ref, watch } from 'vue'
import { CircleAlertIcon, SparklesIcon } from '@lucide/vue'

import MenuItemRow from '@/components/MenuItemRow.vue'
import SuggestionFeedback from '@/components/SuggestionFeedback.vue'
import { Alert, AlertDescription } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Field, FieldLabel } from '@/components/ui/field'
import { Spinner } from '@/components/ui/spinner'
import { Textarea } from '@/components/ui/textarea'
import { ApiError } from '@/api/client'
import * as suggestionsApi from '@/api/suggestions'
import type { FeedbackSignal, Suggestion } from '@/api/suggestions'
import { useCartStore } from '@/stores/cart'
import { isValid } from '@/utils/validity'
import type { Menu, MenuItem } from '@/types'

const props = defineProps<{
  restaurantId: string
  restaurantName: string
  menus: Menu[]
  /** False while offline. */
  canOrder: boolean
}>()
const open = defineModel<boolean>('open', { required: true })
/** A dish was added to the bag from the menu `menuId`. */
const emit = defineEmits<{ added: [menuId: string] }>()

const cart = useCartStore()

const wishes = ref('')
const asking = ref(false)
const error = ref<string | null>(null)
const suggestion = ref<Suggestion | null>(null)
// The feedback given on the current answer, by dish. Kept here because closing the dialog removes its
// content.
const feedback = ref<Record<string, FeedbackSignal | null>>({})

interface SuggestedDish {
  item: MenuItem
  reason: string
  menuId: string
  available: boolean
}

// The answer carries ids only: names and prices come from the menus on the page. A dish added to the
// restaurant since the page was loaded is not there, and is left out.
const dishes = computed<SuggestedDish[]>(() =>
  (suggestion.value?.suggestedMenuItems ?? []).flatMap(({ itemId, reason }) => {
    const found = findDish(itemId)
    return found ? [{ ...found, reason }] : []
  }),
)

/** The dish with this id, taken from a menu available now if there is one. */
function findDish(itemId: string): Omit<SuggestedDish, 'reason'> | null {
  let unavailable: Omit<SuggestedDish, 'reason'> | null = null
  for (const menu of props.menus) {
    const item = menu.categories.flatMap((category) => category.items).find((i) => i.id === itemId)
    if (!item) continue
    if (isValid(menu.validity)) return { item, menuId: menu.id, available: true }
    unavailable ??= { item, menuId: menu.id, available: false }
  }
  return unavailable
}

let requestSeq = 0

watch(
  () => props.restaurantId,
  () => {
    requestSeq++
    wishes.value = ''
    asking.value = false
    error.value = null
    suggestion.value = null
  },
)

function messageFor(err: unknown): string {
  const code = err instanceof ApiError ? err.code : 0
  if (code === 404) return 'This restaurant has no dishes to suggest yet.'
  if (code === 422) return 'No good suggestion came out of that. Try describing it in another way.'
  return 'Suggestions are not available right now. Try again in a moment.'
}

async function ask(): Promise<void> {
  if (asking.value) return
  const request = ++requestSeq
  asking.value = true
  error.value = null
  suggestion.value = null
  try {
    const answer = await suggestionsApi.suggestDishes(props.restaurantId, wishes.value)
    if (request !== requestSeq) return
    suggestion.value = answer
    feedback.value = {}
  } catch (err) {
    if (request === requestSeq) error.value = messageFor(err)
  } finally {
    if (request === requestSeq) asking.value = false
  }
}

function add(dish: SuggestedDish): void {
  cart.add(dish.item.id)
  emit('added', dish.menuId)
}
</script>

<template>
  <Dialog v-model:open="open">
    <DialogContent class="max-h-[90dvh] overflow-y-auto sm:max-w-lg">
      <DialogHeader>
        <DialogTitle>What do you feel like?</DialogTitle>
        <DialogDescription>
          An AI assistant picks dishes from the menu of {{ restaurantName }}. For allergies, always ask the restaurant.
        </DialogDescription>
      </DialogHeader>

      <form class="flex flex-col gap-3" @submit.prevent="ask">
        <Field>
          <FieldLabel for="suggestion-wishes">Your wishes (optional)</FieldLabel>
          <Textarea
            id="suggestion-wishes"
            v-model="wishes"
            rows="2"
            maxlength="300"
            placeholder="Something spicy, without fish"
          />
        </Field>
        <Button type="submit" class="self-end" :disabled="asking || !canOrder">
          <Spinner v-if="asking" data-icon="inline-start" />
          <SparklesIcon v-else data-icon="inline-start" />
          {{ suggestion ? 'Suggest again' : 'Suggest dishes' }}
        </Button>
      </form>

      <div class="flex flex-col gap-4" aria-live="polite">
        <p v-if="asking" class="text-sm text-muted-foreground">Reading the menu: this can take a few seconds.</p>

        <Alert v-if="error" variant="destructive" role="alert">
          <CircleAlertIcon />
          <AlertDescription>{{ error }}</AlertDescription>
        </Alert>

        <template v-if="suggestion">
          <p v-if="dishes.length === 0" class="rounded-xl border border-dashed p-6 text-center text-sm text-muted-foreground">
            Nothing on the menu fits. Try other wishes.
          </p>
          <template v-else>
            <p class="text-sm text-pretty">{{ suggestion.rationale }}</p>
            <ul class="flex flex-col gap-4">
              <li v-for="dish in dishes" :key="dish.item.id" class="flex flex-col gap-1.5">
                <MenuItemRow
                  :item="dish.item"
                  :quantity="cart.items[dish.item.id] ?? 0"
                  :disabled="!dish.available || !canOrder"
                  @add="add(dish)"
                  @remove="cart.decrement(dish.item.id)"
                />
                <div class="flex items-start justify-between gap-3 px-1">
                  <p class="text-sm text-pretty text-muted-foreground">
                    {{ dish.reason }}
                    <span v-if="!dish.available" class="font-medium text-foreground">Its menu is not available right now.</span>
                  </p>
                  <SuggestionFeedback
                    v-if="suggestion.suggestionId"
                    :suggestion-id="suggestion.suggestionId"
                    :item-id="dish.item.id"
                    :item-name="dish.item.name"
                    :model-value="feedback[dish.item.id] ?? null"
                    @update:model-value="feedback[dish.item.id] = $event"
                  />
                </div>
              </li>
            </ul>
          </template>
        </template>
      </div>
    </DialogContent>
  </Dialog>
</template>
