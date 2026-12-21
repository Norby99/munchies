# Introduction

_Munchies_ is an online food ordering platform for two kinds of users. Customers find a restaurant, order from its
menu and choose how to receive the food: delivered home, picked up, or served at the table they booked. Restaurant
managers run their restaurants from the same application: menus, tables, incoming orders and deliveries.

The platform is a set of microservices behind an API gateway, and the web application is its only user interface: a
single-page application (SPA) used on phones by customers on the go and on computers by restaurant staff.

## Scenario

Ordering food online usually means choosing among restaurants that one platform controls, with little say on when
the food arrives. Restaurants, on their side, see orders arrive in bursts that the kitchen cannot always handle.

Munchies tackles both sides:

- the customer picks a time slot that the kitchen can actually meet, and follows the order live until it arrives;
- the manager describes the restaurant (menus, tables, kitchen, drivers, delivery area), and the system only
  accepts the orders and bookings the restaurant can serve.

## Goals of this report

Munchies is shared by several exams of the master's degree. This report covers the web application, as required by
the "Applicazioni e Servizi Web" course:

- the user-centred design of the interface for customers and managers;
- responsiveness and accessibility (WCAG 2.2 level AA);
- the technologies of the frontend and how it talks to the backend;
- the tests with expert and real users.

The backend is described here only as far as the web application needs it. Its design is covered by the reports of
the other courses: [Distributed Systems](../ds/index.md), [Software Architecture and Platforms](../saap/index.md)
and [Software Process Engineering](../spe/index.md).
