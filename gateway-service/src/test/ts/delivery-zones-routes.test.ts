import "./setup-env";
import "../../main/ts/infrastructure/adapter/middleware/routes/routes";
import { describe, expect, it } from "vitest";
import { AuthRole } from "munchies-commons/kotlin/commons-modules";
import { GetDeliveryZonesRoute } from "../../main/ts/infrastructure/adapter/middleware/routes/restaurant/get-delivery-zones.route";
import { GetRestaurantLocationRoute } from "../../main/ts/infrastructure/adapter/middleware/routes/restaurant/get-restaurant-location.route";
import { UpdateDeliveryZonesRoute } from "../../main/ts/infrastructure/adapter/middleware/routes/restaurant/update-delivery-zones.route";

// Delivery zones tell scheduler-service which deliveries may share a driver. Through the gateway any
// signed-in user may read them (customers see them as preferred areas on the delivery area map),
// only managers may replace them. The restaurant's position is readable by customers too: it
// centres the same map.
describe("Delivery zones routes", () => {
  it("serves the zones under the restaurant to any signed-in user", () => {
    const route = new GetDeliveryZonesRoute();
    expect(route.method.name).toBe("GET");
    expect(route.path).toBe("/restaurants/{restaurantId}/delivery-zones/");
    expect(route.authRole?.name).toBe(AuthRole.CUSTOMER.name);
  });

  it("serves the restaurant position to any signed-in user", () => {
    const route = new GetRestaurantLocationRoute();
    expect(route.method.name).toBe("GET");
    expect(route.authRole?.name).toBe(AuthRole.CUSTOMER.name);
  });

  it("replaces them with a manager-only PUT", () => {
    const route = new UpdateDeliveryZonesRoute();
    expect(route.method.name).toBe("PUT");
    expect(route.authRole?.name).toBe(AuthRole.MANAGER.name);
  });

  it("fills the manager id from the session, never from the client", () => {
    const route = new UpdateDeliveryZonesRoute();
    const request = route
      .parseRequest(JSON.stringify({ managerId: "forged", zones: [] }))
      .addId("manager-1");
    expect(request.managerId).toBe("manager-1");
  });
});
