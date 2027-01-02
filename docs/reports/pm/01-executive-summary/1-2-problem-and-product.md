# 1.2 Problem / Opportunity and Product Overview

## Problem and opportunity

Customers want to order food for delivery, takeaway or dine-in and to choose when they receive it. Restaurant
managers need to run their restaurants, menus and incoming orders, while demand arrives in bursts around meals
that a kitchen cannot always absorb.

The academic side of the opportunity is described in [1.1](1-1-project-definition.md#strategic-context).

## Product overview

_Munchies_ is a web application backed by microservices behind an API gateway, with one MongoDB database for
each service that keeps data, Kafka for notifications, and deployment on Docker and Kubernetes.

| Role       | Can                                                                                                        |
|------------|------------------------------------------------------------------------------------------------------------|
| `CUSTOMER` | Register and sign in, search restaurants, browse menus, order for delivery, takeaway or dine-in in a time slot, pay (simulated), follow the order live, book a table |
| `MANAGER`  | Everything a customer can, plus manage restaurants, menus, tables, kitchen and delivery zones, and move incoming orders through their states |
