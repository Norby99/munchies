# User Guide

## Before you start

Start the system as described in [deployment](../07-deployment/deployment.md), then open `https://localhost:5173`.

There are two roles, **manager** and **customer**. The databases start empty, so follow the manager sections first:
customers can only order from restaurants that exist.

## Accounts

### Register and verify the email

Page: `/register`, `/verify`

**Steps**

1. Choose **Order food** (customer) or **Run a restaurant** (manager).
2. Fill in username, email and password (at least 8 characters), then press **Create account**.
3. Open the Mailpit inbox at `http://localhost:8025` and copy the key from the email **Verify your email address**.
4. Paste it into **Verification key** and press **Verify email**. **Skip for now** postpones this step.

**Expected outcome:** you are signed in and your email is verified. The key is valid for 24 hours.

![The verification email in Mailpit, next to the verification page](images/register.png)

### Log in and log out

Page: `/login`

**Steps**

1. Enter your email or username and your password, then press **Sign in**.
2. To leave, open the account menu at the top right and choose **Log out**.

**Expected outcome:** signing in opens the home page of your role, and logging out ends the session. Repeated failed attempts lock the account for one hour.

![The account menu, with Log out](images/login.png)

### Manage your account

Page: `/account`

**Steps**

1. In **Profile**, edit username or email and press **Save changes**.
2. In **Password**, enter the current and the new password, then press **Change password**.
3. In **Delete**, press **Delete my account** and confirm. This is permanent.

**Expected outcome:** the new details are shown in the page header. The account type cannot be changed.

![Profile tab of the account page](images/account.png)

## Manager

### Create a restaurant

Page: `/manager/restaurants`

**Steps**

1. Press **New restaurant** and fill in name, address, phone and email.
2. Place the pin on the map, or type latitude and longitude. **Near me** and deliveries need this position.
3. Press **Save restaurant**.
4. From the `⋮` menu of the restaurant, set **Cuisines**, **Scheduling** (opening hours and slots) and **Tables**.

**Expected outcome:** the restaurant appears in **My restaurants** and customers can find it.

![New restaurant dialog](images/restaurant-creation.png)

### Create a menu

Page: `/manager/restaurants/:restaurantId/menus`

**Steps**

1. Press **Menus** on the restaurant, then **New menu**, and give it a name.
2. Choose its **Availability**: **Always** or **Custom**.
3. Press **Add category**, then **+ Dish** to add dishes with name, description and price.
4. Select a dish to edit it, then press **Save dish**.

**Expected outcome:** customers see the changes right away, and can order while the menu is available.

![Menu builder with a category and its dishes](images/menu.png)

### Set up delivery

Page: `/manager/restaurants/:restaurantId/delivery`

**Steps**

1. From the `⋮` menu, choose **Delivery**.
2. Check the restaurant position.
3. Set **Trips per slot**, **Max km per trip** and **Max detour (km)**.
4. Optionally, draw delivery zones with the polygon tool at the top left of the map.
5. Press **Save delivery settings**.

**Expected outcome:** the settings are kept, and deliveries in the same zone may share a driver. An address outside every zone is still delivered, by a driver of its own.

![Delivery settings with one zone](images/delivery.png)

### Set up the kitchen

Page: `/manager/restaurants/:restaurantId/kitchen`

**Steps**

1. From the `⋮` menu, choose **Kitchen**.
2. Pick the order of the steps, and the minutes each one takes for one item.
3. Set **People preparing** and add the cook stations with their places.
4. Press **Save kitchen**.

**Expected outcome:** the page confirms **Kitchen saved**. The capacity agent that will use this description is not active yet, so it does not change what customers can order.

![Kitchen description](images/kitchen.png)

### Handle orders

Page: `/manager/orders`

**Steps**

1. Open **Orders** and pick the restaurant. Orders are grouped by status, under the kitchen load of the day.
2. Press **Mark as …** on an order to move it to the next status.
3. For a delivery that is on the way, press **Track driver**.

**Expected outcome:** the board and the customer's order page show the new status without reloading.

![Order board of the manager (left) and order page of the customer (right)](images/orders.png)

![Position of the driver of a delivery](images/tracking-driver.png)

### See table bookings

Page: `/manager/bookings`

**Steps**

1. Open **Reservations** and pick the restaurant.
2. Choose a day.

**Expected outcome:** each booking shows time, table and guests. A new booking also raises a notification.

![Reservations of the manager (left) as a customer books a table (right)](images/reservation.png)

## Customer

### Find a restaurant

Page: `/explore`

**Steps**

1. Search by name or address, or filter with **Cuisine**.
2. Press **Near me** and allow the browser to share your position.
3. Open a restaurant to see its menus.

**Expected outcome:** **Near me** lists the restaurants within 1 km, nearest first. Restaurants without a position are not included.

![Restaurants near the customer](images/near-me.png)

### Order and pay

Page: `/r/:restaurantId`, `/r/:restaurantId/checkout`

**Steps**

1. On the restaurant page, add dishes to **Your bag** and press **Go to checkout**.
2. Choose **Delivery** or **Takeaway**, or **At my table** if you have a booking.
3. Pick day and time. For a delivery, also give your position, address, name on the doorbell and phone.
4. Press **Place order**.
5. On the order page, choose the payment method and press **Pay**.

**Expected outcome:** the order is shown as **Paid**, and the restaurant is notified. A paid order cannot be cancelled online.

![Checkout of a delivery order](images/place-order.png)

### Follow an order

Page: `/my-orders`, `/my-orders/:orderId`

**Steps**

1. Open **My orders** and select an order.
2. Watch its status. For a delivery on the way, the page also shows the driver on a map.
3. An unpaid order can be cancelled with **Cancel order**, before the restaurant starts preparing it.

**Expected outcome:** the status updates without reloading, and a notification announces each step. See the right side of the screenshot in [Handle orders](#handle-orders).

### Manage your bookings

Page: `/my-bookings`

**Steps**

1. On the restaurant page, press **Book a table**, choose day, arrival time and guests, and confirm.
2. Open **Reservations** to see your bookings.
3. Press **Change** to move a booking, or cancel it and confirm.

**Expected outcome:** the booking shows the assigned table, and the restaurant sees every change. The confirmation is on the right of the screenshot in [See table bookings](#see-table-bookings).

### Get dish suggestions

Page: `/r/:restaurantId`

**Steps**

1. On the restaurant page, press **Suggest a dish**.
2. Optionally, describe your wishes, then press **Suggest dishes**.
3. Add a suggested dish to your bag, or rate it with thumbs up or down.

**Expected outcome:** dishes of that restaurant are shown, each with a reason, and the ratings are taken into account in later suggestions. With Docker Compose the suggestions are canned, as for the assistant below.

### Ask the assistant

Page: `/assistant`

**Steps**

1. Say what you would like.
2. Choose where to look (**Cuisine or nearby**, or **My choice**) and optionally a budget.
3. Press **Propose an order**.
4. Review the proposal, choose delivery or takeaway and the time, then press **Place order**, or **Discard**.

**Expected outcome:** nothing is ordered until you confirm, and each order is paid on its own page. With Docker Compose the proposals are canned, unless the system is started with `scripts/compose-up-gemini.sh`.

![Request to the assistant](images/assistant-proposal.png)

![Proposal of the assistant](images/assistant-response.png)

## Notifications

Signed-in users receive notifications as pop-ups while the application is open. The bell at the top keeps those
received since the application was opened, until the page is reloaded.

| Recipient | Events                                                                    |
|-----------|---------------------------------------------------------------------------|
| Customer  | Their order is being prepared, ready, on its way or completed             |
| Manager   | An order is placed, paid or cancelled; a table is booked, changed or cancelled |

The verification key is sent by email.

## Troubleshooting

| Problem | Solution |
|---------|----------|
| The browser warns about the certificate | Import the CA certificate, as explained in [deployment](../07-deployment/deployment.md) |
| The verification email does not arrive | With the default setup it stays in the local inbox, at `http://localhost:8025` |
| **Near me** finds nothing, or the wrong area | Check the position the browser reports, and that the restaurants have a position on the map |
