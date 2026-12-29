import { Request, RequestHandler, Response } from "express";
import {
  HttpMethod,
  AuthRole,
  ErrorResponse,
} from "munchies-commons/kotlin/commons-modules";
import {
  RestaurantServiceConfig,
  SearchRestaurantsAPI,
  SearchRestaurantsResponse,
} from "munchies-restaurant-service-shared/kotlin/restaurant-modules";
import { AuthedRequest } from "../../auth";
import { request } from "../internal-client";
import { SimpleRoute } from "../simple-route";

/**
 * GET /restaurants/?q=<text>&lat=<n>&lng=<n>&radiusKm=<n>&cuisine=<names>: customer search of
 * restaurants by name or address, optionally near a point and by cuisine (names separated by
 * commas). Only these query parameters are forwarded (anything else the client adds is dropped); a
 * missing or blank `q` matches every restaurant. The others are forwarded as they are:
 * restaurant-service validates them.
 */
export class SearchRestaurantsRoute
  extends SearchRestaurantsAPI<SearchRestaurantsResponse | ErrorResponse>
  implements SimpleRoute<SearchRestaurantsResponse>
{
  constructor() {
    super();
    let api = this;

    this.path = api.getPath();
    this.method = api.getMethod();
    this.authRole = api.getRequiredAuthRole();
  }

  path: string;
  method: HttpMethod;
  authRole: AuthRole | null;

  async searchRestaurants(
    query: string,
    lat?: string | null,
    lng?: string | null,
    radiusKm?: string | null,
    cuisine?: string | null,
  ): Promise<SearchRestaurantsResponse | ErrorResponse> {
    const uri = process.env.RESTAURANT_SERVICE_URL;
    if (!uri)
      return Promise.resolve(
        new ErrorResponse("Missing Restaurant Service URL", 500),
      );

    const params = new URLSearchParams({
      [RestaurantServiceConfig.SEARCH_QUERY_PARAM]: query,
    });
    const filters = {
      [RestaurantServiceConfig.LAT_QUERY_PARAM]: lat,
      [RestaurantServiceConfig.LNG_QUERY_PARAM]: lng,
      [RestaurantServiceConfig.RADIUS_KM_QUERY_PARAM]: radiusKm,
      [RestaurantServiceConfig.CUISINE_QUERY_PARAM]: cuisine,
    };
    for (const [name, value] of Object.entries(filters)) {
      if (value != null) params.set(name, value);
    }
    return request<SearchRestaurantsResponse>(
      `${uri}${this.path}?${params.toString()}`,
      this.method,
      "",
      this.parseResponse,
      this.parseError,
    );
  }

  private handler: {
    forward: (
      req: AuthedRequest,
    ) => Promise<SearchRestaurantsResponse | ErrorResponse>;
    respond: RequestHandler;
  } = {
    forward: async (req: AuthedRequest) => {
      try {
        // Express parses a repeated parameter (?q=a&q=b) into an array: keep only the first.
        const param = (name: string): string | undefined => {
          const raw = req.query?.[name];
          const first = Array.isArray(raw) ? raw[0] : raw;
          return first === undefined ? undefined : String(first);
        };
        return await this.searchRestaurants(
          param(RestaurantServiceConfig.SEARCH_QUERY_PARAM) ?? "",
          param(RestaurantServiceConfig.LAT_QUERY_PARAM),
          param(RestaurantServiceConfig.LNG_QUERY_PARAM),
          param(RestaurantServiceConfig.RADIUS_KM_QUERY_PARAM),
          param(RestaurantServiceConfig.CUISINE_QUERY_PARAM),
        );
      } catch (err: any) {
        return new ErrorResponse(
          "SearchRestaurants forward: \n" + String(err),
          500,
        );
      }
    },
    respond: async (req: Request, res: Response) => {
      const result = await this.forward(req as AuthedRequest);
      res.status(result.code).type("json").send(result.toJson());
    },
  };

  forward = this.handler.forward;
  respond = this.handler.respond;
}
