import "./setup-env";
import "../../main/ts/infrastructure/adapter/middleware/routes/routes";
import { afterEach, describe, expect, it, vi } from "vitest";
import { AuthRole, ErrorResponse } from "munchies-commons/kotlin/commons-modules";
import * as internalClient from "../../main/ts/infrastructure/adapter/middleware/routes/internal-client";
import { GetCuisinesRoute } from "../../main/ts/infrastructure/adapter/middleware/routes/restaurant/get-cuisines.route";
import { restaurantRoutes } from "../../main/ts/infrastructure/adapter/middleware/routes/restaurant/restaurant.routes";
import { UpdateCuisinesRoute } from "../../main/ts/infrastructure/adapter/middleware/routes/restaurant/update-cuisines.route";

const ok = { code: 200, toJson: () => JSON.stringify({ result: [], code: 200 }) } as any;

// What a restaurant cooks. Any signed-in user may read it, only the restaurant's manager may
// replace it: restaurant-service checks the ownership, with the manager id the gateway gives it.
describe("Cuisines routes", () => {
  const originalUrl = process.env.RESTAURANT_SERVICE_URL;

  afterEach(() => {
    if (originalUrl === undefined) delete process.env.RESTAURANT_SERVICE_URL;
    else process.env.RESTAURANT_SERVICE_URL = originalUrl;
    vi.restoreAllMocks();
  });

  it("are registered on the gateway: GET for any signed-in user, PUT for managers", () => {
    const registered = restaurantRoutes
      .filter((route) => route.path === "/restaurants/{restaurantId}/cuisines/")
      .map((route) => `${route.method.name} ${route.authRole?.name}`);

    expect(registered).toEqual([`GET ${AuthRole.CUSTOMER.name}`, `PUT ${AuthRole.MANAGER.name}`]);
  });

  it("read the cuisines of the restaurant in the path", async () => {
    process.env.RESTAURANT_SERVICE_URL = "http://restaurant-service";
    const spy = vi.spyOn(internalClient, "request").mockResolvedValue(ok);

    await new GetCuisinesRoute().forward({ params: { restaurantId: "rest-1" } } as any);

    expect(spy.mock.calls[0][0]).toBe("http://restaurant-service/restaurants/rest-1/cuisines/");
    expect((spy.mock.calls[0][1] as any).name).toBe("GET");
  });

  it("replace them with the manager id from the session, never from the client", async () => {
    process.env.RESTAURANT_SERVICE_URL = "http://restaurant-service";
    const spy = vi.spyOn(internalClient, "request").mockResolvedValue(ok);

    await new UpdateCuisinesRoute().forward({
      params: { restaurantId: "rest-1" },
      body: JSON.stringify({ managerId: "forged", cuisines: ["PIZZA", "SUSHI"] }),
      user: { id: "manager-1", role: AuthRole.MANAGER },
    } as any);

    expect(spy.mock.calls[0][0]).toBe("http://restaurant-service/restaurants/rest-1/cuisines/");
    expect((spy.mock.calls[0][1] as any).name).toBe("PUT");
    expect(JSON.parse(spy.mock.calls[0][2])).toEqual({
      managerId: "manager-1",
      cuisines: ["PIZZA", "SUSHI"],
    });
  });

  it("return 500 when RESTAURANT_SERVICE_URL is missing", async () => {
    delete process.env.RESTAURANT_SERVICE_URL;

    const res = await new GetCuisinesRoute().forward({ params: { restaurantId: "rest-1" } } as any);

    expect(res).toBeInstanceOf(ErrorResponse);
    expect(res.code).toBe(500);
  });
});
