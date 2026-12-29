#!/usr/bin/env bash
#
# Fills the local stack with restaurants to try things on: menus, cuisines, position, opening hours,
# delivery settings and tables. They belong to an existing manager, so that account can edit them.
#
# Can be run again: a restaurant the manager already has, by name, is left as it is. One that fails
# half way is removed. Names, addresses and phone numbers are invented.
#
# Usage: [MANAGER=root] [LAT=44.139] [LNG=12.243] scripts/populate-restaurants.sh
#   MANAGER   username of the manager who gets the restaurants
#   LAT, LNG  centre of the area: put your own position here to find them with "Near me"

set -euo pipefail

MANAGER=${MANAGER:-root}
LAT=${LAT:-44.139}
LNG=${LNG:-12.243}
RESTAURANT_SERVICE=${RESTAURANT_SERVICE:-http://localhost:8087}
# The container of user-service's database, found by its port in config/mongodb/docker-compose.yml.
USER_DB=${USER_DB:-$(docker ps -q --filter publish=27019)}

for tool in curl jq docker; do
  command -v "$tool" >/dev/null || { echo "$tool is needed." >&2; exit 1; }
done
if [[ -z "$USER_DB" ]] || ! curl -sf -m 5 -o /dev/null "$RESTAURANT_SERVICE/restaurants/"; then
  echo "The stack is not running: start it with ./gradlew composeUp." >&2
  exit 1
fi

# Only the id is read, so no password is needed.
manager_id=$(docker exec -e MANAGER="$MANAGER" "$USER_DB" mongosh --quiet user-service --eval \
  'print(db.user_document.findOne({ username: process.env.MANAGER, role: "MANAGER" })?._id ?? "")')
if [[ -z "$manager_id" ]]; then
  echo "No manager called \"$MANAGER\": register one, or pass MANAGER=<username>." >&2
  exit 1
fi

# send METHOD PATH JSON: prints the result of the answer.
send() {
  local answer
  if ! answer=$(curl -sS --fail-with-body -m 20 -X "$1" -H 'Content-Type: application/json' -d "$3" "$RESTAURANT_SERVICE$2"); then
    echo "$1 $2 failed: $answer" >&2
    return 1
  fi
  jq -c .result <<<"$answer"
}

unfinished=""
remove_unfinished() {
  [[ -z "$unfinished" ]] && return
  echo "Removing the restaurant that was not finished." >&2
  send DELETE "/restaurants/$unfinished" "$(jq -cn --arg m "$manager_id" '{managerId: $m}')" >/dev/null || true
}
trap remove_unfinished EXIT

existing=$(curl -sS --fail-with-body -m 20 "$RESTAURANT_SERVICE/restaurants/manager/$manager_id/" | jq -r '.result[].name')
created=0
skipped=0
dishes=0

# add_restaurant NAME CUISINES ADDRESS KM_NORTH KM_EAST DELIVERS
add_restaurant() {
  local slug
  slug=$(iconv -t ascii//TRANSLIT <<<"$1" | tr 'A-Z' 'a-z' | tr -cd 'a-z0-9')
  rid=$(send POST /restaurants/ "$(jq -cn --arg m "$manager_id" --arg n "$1" --arg a "$3" --arg e "$slug@example.com" \
    '{managerId: $m, name: $n, address: $a, phone: "0547 000000", email: $e}')" | jq -r .)
  unfinished=$rid
  send PUT "/restaurants/$rid/cuisines" "$(jq -cn --arg m "$manager_id" --arg c "$2" \
    '{managerId: $m, cuisines: ($c | split(","))}')" >/dev/null
  # Close enough at this scale: one degree of latitude is 111 km.
  send PUT "/restaurants/$rid/location" "$(jq -cn --arg m "$manager_id" --argjson lat "$LAT" --argjson lng "$LNG" \
    --argjson n "$4" --argjson e "$5" \
    '{managerId: $m, lat: ($lat + $n / 111), lng: ($lng + $e / (111 * ($lat * 3.14159265 / 180 | cos)))}')" >/dev/null
  send PUT "/restaurants/$rid/tables" "$(jq -cn --arg m "$manager_id" \
    '{managerId: $m, tables: [[2, 2, 4, 4, 6, 8] | to_entries[] | {number: (.key + 1), seats: .value}]}')" >/dev/null
  # Without a policy there are no deliveries.
  if [[ "$6" == yes ]]; then
    send PUT "/restaurants/$rid/capacity-policy" "$(jq -cn --arg m "$manager_id" \
      '{managerId: $m, slotMinutes: 30, maxCapacityUnits: 20, opening: "11:00", closing: "23:00", prepLeadMinutes: 30,
        maxAdvanceDays: 7, maxTripsPerSlot: 3, maxTripKmBudget: 15, maxDetourKm: 2}')" >/dev/null
  fi
}

# add_menu NAME [HOURS]: HOURS such as 12:00-15:00; without them the menu is always available.
add_menu() {
  mid=$(send POST "/restaurant/$rid/menus" "$(jq -cn --arg m "$manager_id" --arg n "$1" '{managerId: $m, name: $n}')" | jq -r .id)
  if [[ -n "${2:-}" ]]; then
    send PUT "/restaurant/$rid/menus/$mid" "$(jq -cn --arg m "$manager_id" --arg n "$1" --arg s "${2%-*}" --arg e "${2#*-}" \
      '{managerId: $m, name: $n, validity: [{type: "HOURS", value: {start: $s, end: $e}}]}')" >/dev/null
  fi
}

finish_restaurant() {
  [[ -z "$unfinished" ]] && return
  unfinished=""
  created=$((created + 1))
  echo "added    $name"
}

echo "Restaurants for the manager \"$MANAGER\", around $LAT, $LNG:"
# The list is below the script. Each line starts with what it is:
#   R name|cuisines|address|km north|km east|delivers     M menu|hours     C category     D dish|description|price
while IFS= read -r line; do
  kind=${line%% *}
  IFS='|' read -ra field <<<"${line#* }"
  if [[ "$kind" == R ]]; then
    finish_restaurant
    name=${field[0]}
    skip=""
    if grep -qxF -- "$name" <<<"$existing"; then
      skip=yes
      skipped=$((skipped + 1))
      echo "exists   $name"
      continue
    fi
    add_restaurant "${field[@]}"
    continue
  fi
  [[ -n "$skip" ]] && continue
  case "$kind" in
    M) add_menu "${field[@]}" ;;
    C) cid=$(send POST "/restaurant/$rid/menus/$mid/categories" "$(jq -cn --arg n "${field[0]}" '{name: $n}')" | jq -r .id) ;;
    D)
      send POST "/restaurant/$rid/menus/$mid/categories/$cid/items" "$(jq -cn --arg n "${field[0]}" --arg d "${field[1]}" --arg p "${field[2]}" \
        '{name: $n, description: $d, price: $p}')" >/dev/null
      dishes=$((dishes + 1))
      ;;
  esac
done <<'LIST'
R Pizzeria Il Forno Matto|PIZZA,ITALIAN|Via dei Platani 12, Cesena|0.2|0.3|yes
M All day
C Classic pizzas
D Margherita|Tomato, mozzarella and basil|6.50
D Marinara|Tomato, garlic and oregano, vegan|5.50
D Diavola|Tomato, mozzarella and spicy salami|8.50
D Capricciosa|Ham, mushrooms, artichokes and olives|9.50
D Quattro formaggi|Mozzarella, gorgonzola, fontina and parmesan|9.00
C Special pizzas
D Tartufo|Mozzarella, truffle cream and porcini mushrooms|13.00
D Ortolana|Tomato, mozzarella and grilled vegetables|9.00
D Bufala|Tomato, buffalo mozzarella and cherry tomatoes|10.50
C Starters
D Olive all'ascolana|Fried stuffed olives, 8 pieces|5.50
D Bruschette|Toasted bread, tomato and basil, 3 pieces|4.50
C Drinks
D Still water 1 l|Bottle|2.00
D Cola 33 cl|Can|2.50
D Craft lager 50 cl|Bottle, contains alcohol|5.50
R Pizza al Volo|PIZZA|Via delle Ginestre 5, Cesena|-0.4|0.5|yes
M All day
C Pizza by the slice
D Slice margherita|Tomato and mozzarella|2.50
D Slice potato and rosemary|No tomato, vegan|2.80
D Slice sausage and friarielli|Sausage and bitter greens|3.20
C Family pan pizzas
D Family margherita|Serves three to four|18.00
D Family half and half|Half margherita, half spicy salami, serves three to four|21.00
D Family vegetables|Courgettes, aubergines and peppers, serves three to four|20.00
C Drinks
D Still water 50 cl|Bottle|1.20
D Orange soda 33 cl|Can|2.20
R Trattoria della Nonna Pia|ITALIAN|Piazza del Mercato 3, Cesena|0.5|-0.2|yes
M All day
C Starters
D Cured meats and piadina|Ham, salami and flatbread for two|14.00
D Squacquerone and figs|Soft cheese with caramelised figs|8.00
C Pasta
D Tagliatelle al ragù|Egg pasta with beef and pork ragù|10.50
D Cappelletti in brodo|Cheese-filled pasta in meat broth|11.50
D Strozzapreti with vegetables|Courgettes, tomatoes and basil, no meat|9.50
D Lasagne|Baked with ragù and béchamel|10.00
C Mains
D Mixed grill|Sausage, ribs and pork belly|16.00
D Chicken cacciatora|Stewed with tomato and olives|13.00
D Roast potatoes|With rosemary|4.50
C Desserts
D Zuppa inglese|Custard, chocolate and soaked sponge, contains alcohol|5.50
D Panna cotta|With berries|5.00
M Lunch|12:00-15:00
C Lunch deals
D Pasta of the day and water|Ask for today's sauce|9.00
D Main, side and water|Meat or vegetables|12.00
R Sushi Hanami|SUSHI,JAPANESE|Via dei Ciliegi 21, Cesena|0.6|0.4|yes
M All day
C Nigiri
D Salmon nigiri|2 pieces|4.00
D Tuna nigiri|2 pieces|5.00
D Prawn nigiri|2 pieces, contains crustaceans|4.50
C Rolls
D California roll|Crab, avocado and cucumber, 8 pieces|9.00
D Spicy tuna roll|Tuna and chilli mayonnaise, 8 pieces|10.50
D Avocado roll|Avocado and sesame, vegan, 8 pieces|7.00
D Rainbow roll|Mixed fish on a crab roll, 8 pieces|13.00
C Boxes
D Sushi box 18 pieces|Chef's selection for one|19.00
D Sushi box 40 pieces|Chef's selection for two or three|39.00
C Sides
D Miso soup|Tofu and seaweed|3.50
D Edamame|Steamed soy beans with salt, vegan|4.00
D Green tea|Hot|2.50
R Ramen Kaze|JAPANESE|Via del Vento 8, Cesena|-0.3|-0.5|yes
M All day
C Ramen
D Shoyu ramen|Soy broth, pork, egg and noodles|12.00
D Tonkotsu ramen|Pork bone broth, pork belly and egg|13.50
D Miso vegetable ramen|Vegetable broth, tofu and corn, vegan|11.50
C Rice bowls
D Chicken katsu curry|Breaded chicken, curry sauce and rice|12.50
D Beef gyudon|Sliced beef and onions on rice|12.00
C Small plates
D Pork gyoza|5 pieces|6.00
D Vegetable gyoza|5 pieces, vegan|5.50
D Karaage|Fried chicken with lemon|7.00
C Desserts
D Mochi|Red bean, 2 pieces|4.50
R Giada Garden|CHINESE|Via della Seta 17, Cesena|0.8|-0.3|yes
M All day
C Starters
D Spring rolls|Vegetables, 2 pieces|3.50
D Steamed dumplings|Pork and cabbage, 6 pieces|6.00
C Rice and noodles
D Cantonese rice|Egg, ham and peas|5.50
D Spaghetti with vegetables|Stir-fried soy noodles, vegan|6.00
D Rice noodles with beef|With spring onions|8.00
C Mains
D Almond chicken|Contains nuts|7.50
D Sweet and sour pork|With pineapple and peppers|7.50
D Mapo tofu|Spicy, with minced pork|8.00
D Stir-fried greens|With garlic, vegan|5.00
C Drinks
D Jasmine tea|Pot for two|3.00
R Namaste Kitchen|INDIAN,VEGETARIAN|Via delle Spezie 9, Cesena|-0.6|0.1|yes
M All day
C Starters
D Vegetable samosas|2 pieces, vegan|4.50
D Onion bhaji|Fried onion fritters, vegan|4.50
C Curries
D Butter chicken|Mild, tomato and cream|11.50
D Lamb rogan josh|Medium hot|13.00
D Chicken vindaloo|Very hot|11.50
D Palak paneer|Spinach and fresh cheese, vegetarian|10.00
D Chana masala|Chickpeas, vegan|9.00
D Dal tadka|Yellow lentils, vegan|8.00
C Bread and rice
D Garlic naan|Flatbread from the tandoor|3.00
D Basmati rice|Steamed|3.00
D Chicken biryani|Spiced rice with chicken|12.00
C Drinks
D Mango lassi|Yogurt and mango|4.00
R Bangkok Express|THAI|Viale dell'Oriente 30, Cesena|1.6|0.8|yes
M All day
C Noodles and rice
D Pad thai with prawns|Rice noodles, prawns and peanuts|11.50
D Pad thai with tofu|Rice noodles, tofu and peanuts, vegetarian|10.00
D Pineapple fried rice|With cashew nuts|10.00
C Curries
D Green curry with chicken|Hot, with coconut milk|12.00
D Massaman beef curry|Mild, with potatoes and peanuts|13.50
C Soups and salads
D Tom yum soup|Hot and sour, with prawns|8.50
D Green papaya salad|Spicy, with peanuts|8.00
C Desserts
D Mango sticky rice|With coconut milk, vegan|6.00
R Cantina El Cactus|MEXICAN|Via del Sole 44, Cesena|-1.2|1.1|yes
M All day
C Tacos
D Tacos al pastor|Pork and pineapple, 3 pieces|9.50
D Tacos de pescado|Fried fish and cabbage, 3 pieces|10.50
D Tacos with black beans|Beans, corn and avocado, vegan, 3 pieces|8.50
C Burritos
D Beef burrito|Beef, rice, beans and cheese|11.00
D Chicken burrito|Chicken, rice, beans and cheese|10.50
C To share
D Nachos with guacamole|Tortilla chips and avocado, vegan|7.00
D Chili con carne|Beef and beans, hot|10.00
D Party platter|Nachos, quesadillas and wings for four|29.00
C Desserts
D Churros|With chocolate sauce|5.50
R Burger Officina|BURGER,AMERICAN|Via dei Meccanici 2, Cesena|0.3|-0.7|yes
M All day
C Burgers
D Classic cheeseburger|Beef, cheddar, lettuce and tomato|9.50
D Bacon double|Two beef patties, bacon and cheddar|13.00
D Crispy chicken burger|Fried chicken and coleslaw|10.00
D Veggie burger|Chickpea patty and grilled vegetables|9.50
D Kids burger|Small beef burger with ketchup|6.50
C Sides
D French fries|Large portion|4.00
D Onion rings|8 pieces|4.50
D Chicken wings|6 pieces with barbecue sauce|7.00
C Drinks
D Vanilla milkshake|With cream|5.00
D Cola 33 cl|Can|2.50
R Taverna Egeo|GREEK|Via delle Isole 11, Cesena|0.1|-1.8|yes
M All day
C Pita
D Pork gyros pita|With tzatziki, tomato and onion|6.50
D Chicken gyros pita|With tzatziki, tomato and onion|6.50
D Falafel pita|With tahini, vegan|6.00
C Plates
D Moussaka|Aubergine, minced beef and béchamel|11.00
D Souvlaki plate|Pork skewers, pita and fries|12.50
D Greek salad|Feta, olives, tomato and cucumber|7.50
C Dips
D Tzatziki with pita|Yogurt, cucumber and garlic|4.50
C Desserts
D Baklava|Honey and walnuts|4.50
R Beirut Mezze|MIDDLE_EASTERN,VEGETARIAN|Corso dei Cedri 6, Cesena|-0.5|-0.3|yes
M All day
C Mezze
D Hummus with pita|Chickpeas and tahini, vegan|5.50
D Baba ganoush|Smoked aubergine, vegan|5.50
D Tabbouleh|Parsley, bulgur and tomato, vegan|5.50
D Falafel|6 pieces, vegan|6.00
D Mezze for two|Five dips and salads with bread, vegetarian|18.00
C Grill
D Shish taouk|Chicken skewers with garlic sauce|11.50
D Lamb kofta|With onion and parsley|12.50
C Wraps
D Chicken shawarma|With pickles and garlic sauce|7.50
R Osteria del Molo|SEAFOOD,ITALIAN|Lungomare dei Pini 70, Cesenatico|3.5|4.0|yes
M All day
C Starters
D Fried calamari|With lemon|11.00
D Mussels marinara|Tomato, garlic and parsley|10.00
D Marinated anchovies|Oil, lemon and pink pepper|9.00
C Pasta
D Spaghetti with clams|White wine and garlic|14.00
D Seafood risotto|Prawns, mussels and squid|15.50
C Mains
D Grilled sea bass|With potatoes|18.00
D Mixed fried fish|Prawns, squid and small fish|16.00
D Grilled vegetables|Seasonal, vegan|5.50
M Evening tasting|19:00-23:00
C Tasting menus
D Fish tasting menu|Starter, pasta, main and dessert for one|38.00
R Verde Radice|VEGAN,VEGETARIAN|Via dell'Orto 15, Cesena|0.4|0.7|yes
M All day
C Bowls
D Buddha bowl|Quinoa, chickpeas, avocado and beetroot|10.50
D Tofu poke|Rice, marinated tofu, edamame and mango|11.00
D Lentil and spinach bowl|Warm, gluten-free|9.50
C Mains
D Seitan burger|With sweet potato fries|11.50
D Vegetable lasagne|With soy béchamel|10.00
D Pumpkin soup|With toasted seeds, nut-free|7.00
C Desserts
D Raw cacao cake|Contains nuts|5.50
D Fruit salad|Seasonal fruit|4.50
C Drinks
D Ginger kombucha|Bottle|4.00
R Dolce Vita Gelateria|DESSERT|Viale delle Rose 1, Cesena|0.1|0.1|no
M All day
C Gelato
D Gelato tub 500 g|Choose up to four flavours on pickup|10.00
D Lemon sorbet tub 500 g|Vegan|10.00
C Cakes
D Tiramisù|Coffee and mascarpone|5.00
D Chocolate and hazelnut cake|Slice, contains nuts|5.50
D Fruit tart|Slice, with custard|4.50
D Birthday cake|Sponge, cream and strawberries for ten|32.00
C Drinks
D Hot chocolate|With whipped cream|4.00
LIST
finish_restaurant

echo "$created added with $dishes dishes, $skipped already there."
