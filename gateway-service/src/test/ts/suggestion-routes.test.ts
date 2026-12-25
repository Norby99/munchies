import "./setup-env";
import "../../main/ts/infrastructure/adapter/middleware/routes/routes";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { AuthRole, ErrorResponse } from "munchies-commons/kotlin/commons-modules";
import {
  getPastPositiveSuggestionsResponseFromJson,
  submitFeedbackResponseFromJson,
  suggestItemResponseFromJson,
} from "munchies-suggestion-service-shared/kotlin/suggestion-modules";
import { applyRoutes } from "../../main/ts/infrastructure/adapter/middleware/routes/routes";
import * as internalClient from "../../main/ts/infrastructure/adapter/middleware/routes/internal-client";
import { GetPastPositiveSuggestionsRoute } from "../../main/ts/infrastructure/adapter/middleware/routes/suggestion/get-past-positive-suggestions.route";
import { SubmitFeedbackRoute } from "../../main/ts/infrastructure/adapter/middleware/routes/suggestion/submit-feedback.route";
import { SuggestMenuItemRoute } from "../../main/ts/infrastructure/adapter/middleware/routes/suggestion/suggest-menu-item.route";

// Bodies as suggestion-service writes them, null fields included.
const SUGGESTION_JSON = JSON.stringify({
  code: 200,
  result: {
    confidence: { level: "HIGH" },
    rationale: "It is spicy",
    suggestedMenuItems: [{ itemId: "item-1", reason: "Spicy salami" }],
    suggestionId: "sugg-1",
  },
});
const FEEDBACK_JSON = JSON.stringify({ code: 200, result: "Feedback recorded" });
const POSITIVES_JSON = JSON.stringify({
  code: 200,
  result: [
    {
      itemId: "item-1",
      reason: "Spicy salami",
      signal: "ACCEPTED",
      stars: null,
      suggestedAt: "2026-12-25T16:59:16.728Z",
      suggestionId: "sugg-1",
    },
  ],
});

const customer = { id: "cust-1", role: AuthRole.CUSTOMER };

const suggestRequest = () =>
  ({
    body: Buffer.from(
      JSON.stringify({
        dto: {
          userId: "someone-else",
          restaurantId: "rest-1",
          userPreferences: [{ preference: "spicy" }],
        },
      }),
    ),
    user: customer,
  }) as any;

const feedbackRequest = () =>
  ({
    params: { id: "sugg-1" },
    body: Buffer.from(
      JSON.stringify({ dto: { userId: "someone-else", signal: "ACCEPTED", itemId: "item-1" } }),
    ),
    user: customer,
  }) as any;

const positivesRequest = () =>
  ({
    params: { restaurantId: "rest-1" },
    query: { userId: "someone-else" },
    user: customer,
  }) as any;

function mockResponse() {
  const res: any = {
    status: vi.fn(() => res),
    type: vi.fn(() => res),
    send: vi.fn((body: string) => {
      res.body = body;
      return res;
    }),
  };
  return res;
}

describe("suggestion routes", () => {
  const originalUrl = process.env.SUGGESTION_SERVICE_URL;

  beforeEach(() => {
    process.env.SUGGESTION_SERVICE_URL = "http://suggestion-service";
  });

  afterEach(() => {
    if (originalUrl === undefined) delete process.env.SUGGESTION_SERVICE_URL;
    else process.env.SUGGESTION_SERVICE_URL = originalUrl;
    vi.restoreAllMocks();
  });

  it("are registered on the gateway for customers", () => {
    const registered: string[] = [];
    const record = (method: string) =>
      vi.fn((path: string) => {
        registered.push(`${method} ${path}`);
        return app;
      });
    const app: any = {
      get: record("GET"),
      post: record("POST"),
      put: record("PUT"),
      patch: record("PATCH"),
      delete: record("DELETE"),
    };

    applyRoutes(app);

    expect(registered).toEqual(
      expect.arrayContaining([
        "POST /suggestion",
        "POST /suggestion/:id/feedback",
        "GET /suggestion/restaurant/:restaurantId/positive",
      ]),
    );
    for (const route of [
      new SuggestMenuItemRoute(),
      new SubmitFeedbackRoute(),
      new GetPastPositiveSuggestionsRoute(),
    ]) {
      expect(route.authRole?.name).toBe(AuthRole.CUSTOMER.name);
    }
  });

  it.each([
    ["suggest", () => new SuggestMenuItemRoute().forward(suggestRequest())],
    ["feedback", () => new SubmitFeedbackRoute().forward(feedbackRequest())],
    ["past positives", () => new GetPastPositiveSuggestionsRoute().forward(positivesRequest())],
  ])("%s answers 500 when SUGGESTION_SERVICE_URL is missing", async (_name, forward) => {
    delete process.env.SUGGESTION_SERVICE_URL;
    const spy = vi.spyOn(internalClient, "request");

    const res = await forward();

    expect(res.code).toBe(500);
    expect(spy).not.toHaveBeenCalled();
  });

  it("suggest stamps the caller's id and waits up to 45 s for the model", async () => {
    const spy = vi
      .spyOn(internalClient, "request")
      .mockResolvedValue(suggestItemResponseFromJson(SUGGESTION_JSON));

    await new SuggestMenuItemRoute().forward(suggestRequest());

    const [uri, method, body, , , timeoutMs] = spy.mock.calls[0];
    expect(uri).toBe("http://suggestion-service/suggestion");
    expect((method as any).name).toBe("POST");
    expect(JSON.parse(body)).toEqual({
      dto: {
        userId: "cust-1",
        restaurantId: "rest-1",
        userPreferences: [{ preference: "spicy" }],
      },
    });
    expect(timeoutMs).toBe(45_000);
  });

  it("feedback stamps the caller's id, ignoring the one in the body", async () => {
    const spy = vi
      .spyOn(internalClient, "request")
      .mockResolvedValue(submitFeedbackResponseFromJson(FEEDBACK_JSON));

    await new SubmitFeedbackRoute().forward(feedbackRequest());

    expect(spy.mock.calls[0][0]).toBe("http://suggestion-service/suggestion/sugg-1/feedback");
    expect((spy.mock.calls[0][1] as any).name).toBe("POST");
    expect(JSON.parse(spy.mock.calls[0][2]).dto).toMatchObject({
      userId: "cust-1",
      signal: "ACCEPTED",
      itemId: "item-1",
    });
  });

  it("past positives reads the caller's own history, whatever the query string says", async () => {
    const spy = vi
      .spyOn(internalClient, "request")
      .mockResolvedValue(getPastPositiveSuggestionsResponseFromJson(POSITIVES_JSON));

    await new GetPastPositiveSuggestionsRoute().forward(positivesRequest());

    expect(spy.mock.calls[0][0]).toBe(
      "http://suggestion-service/suggestion/restaurant/rest-1/positive?userId=cust-1",
    );
    expect((spy.mock.calls[0][1] as any).name).toBe("GET");
  });

  it("passes upstream refusals through", async () => {
    vi.spyOn(internalClient, "request").mockResolvedValue(
      new ErrorResponse("Restaurant not found or it has no menu", 404),
    );

    const res = await new SuggestMenuItemRoute().forward(suggestRequest());

    expect(res.code).toBe(404);
  });

  // Only the network is faked here: the shared parser rejects any field it does not know, so an
  // extra one in the service's answer would turn a good suggestion into a 500.
  describe("relay the service's own JSON", () => {
    it("for a suggestion", async () => {
      vi.spyOn(internalClient.axiosClient, "post").mockResolvedValue({
        status: 200,
        data: SUGGESTION_JSON,
      });

      const res = mockResponse();
      await new SuggestMenuItemRoute().respond(suggestRequest(), res, () => {});

      expect(res.status).toHaveBeenCalledWith(200);
      expect(JSON.parse(res.body)).toEqual(JSON.parse(SUGGESTION_JSON));
    });

    it("for feedback", async () => {
      vi.spyOn(internalClient.axiosClient, "post").mockResolvedValue({
        status: 200,
        data: FEEDBACK_JSON,
      });

      const res = mockResponse();
      await new SubmitFeedbackRoute().respond(feedbackRequest(), res, () => {});

      expect(res.status).toHaveBeenCalledWith(200);
      expect(JSON.parse(res.body)).toEqual(JSON.parse(FEEDBACK_JSON));
    });

    it("for past positives", async () => {
      vi.spyOn(internalClient.axiosClient, "get").mockResolvedValue({
        status: 200,
        data: POSITIVES_JSON,
      });

      const res = mockResponse();
      await new GetPastPositiveSuggestionsRoute().respond(positivesRequest(), res, () => {});

      expect(res.status).toHaveBeenCalledWith(200);
      expect(JSON.parse(res.body).result).toHaveLength(1);
      expect(JSON.parse(res.body).result[0]).toMatchObject({
        itemId: "item-1",
        signal: "ACCEPTED",
        suggestionId: "sugg-1",
      });
    });
  });
});
