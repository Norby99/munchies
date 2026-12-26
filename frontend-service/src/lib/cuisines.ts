// What a restaurant cooks: the fixed list `Cuisine` in restaurant-service, with the names shown to
// people. The API refuses any other value, so a cuisine added there has to be added here too.

const LABELS = {
  ITALIAN: 'Italian',
  PIZZA: 'Pizza',
  JAPANESE: 'Japanese',
  SUSHI: 'Sushi',
  CHINESE: 'Chinese',
  INDIAN: 'Indian',
  THAI: 'Thai',
  MEXICAN: 'Mexican',
  AMERICAN: 'American',
  BURGER: 'Burger',
  GREEK: 'Greek',
  MIDDLE_EASTERN: 'Middle Eastern',
  SEAFOOD: 'Seafood',
  VEGETARIAN: 'Vegetarian',
  VEGAN: 'Vegan',
  DESSERT: 'Dessert',
  OTHER: 'Other',
} as const

export type Cuisine = keyof typeof LABELS

export const CUISINES = Object.keys(LABELS) as Cuisine[]

/** Most cuisines one restaurant can have (enforced by restaurant-service). */
export const MAX_CUISINES = 5

export function isCuisine(name: string): name is Cuisine {
  return Object.hasOwn(LABELS, name)
}

export function cuisineLabel(cuisine: Cuisine): string {
  return LABELS[cuisine]
}
