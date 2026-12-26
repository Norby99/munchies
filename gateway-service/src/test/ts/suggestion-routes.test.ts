import "./setup-env";
import "../../main/ts/infrastructure/adapter/middleware/routes/routes";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { AuthRole, ErrorResponse } from "munchies-commons/kotlin/commons-modules";
import {
  getPastPositiveSuggestionsResponseFromJson,
  orderProposalResponseFromJson,
  submitFeedbackResponseFromJson,
  suggestItemResponseFromJson,
} from "munchies-suggestion-service-shared/kotlin/suggestion-modules";
import { applyRoutes } from "../../main/ts/infrastructure/adapter/middleware/routes/routes";
import * as internalClient from "../../main/ts/infrastructure/adapter/middleware/routes/internal-client";
import { ConfirmProposalRoute } from "../../main/ts/infrastructure/adapter/middleware/routes/suggestion/confirm-proposal.route";
import { DiscardProposalRoute } from "../../main/ts/infrastructure/adapter/middleware/routes/suggestion/discard-proposal.route";
import { GetPastPositiveSuggestionsRoute } from "../../main/ts/infrastructure/adapter/middleware/routes/suggestion/get-past-positive-suggestions.route";
import { GetProposalRoute } from "../../main/ts/infrastructure/adapter/middleware/routes/suggestion/get-proposal.route";
import { ProposeOrderRoute } from "../../main/ts/infrastructure/adapter/middleware/routes/suggestion/propose-order.route";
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

const PROPOSAL_JSON = JSON.stringify({
  code: 200,
  result: {
    id: "prop-1",
    status: "PROPOSED",
    rationale: "A bit of both",
    orders: [
      {
        restaurantId: "rest-1",
        restaurantName: "Da Mario",
        lines: [
          { itemId: "item-1", name: "Diavola", quantity: 2, unitPriceCents: 950, reason: "Spicy" },
        ],
        totalCents: 1900,
        status: "PROPOSED",
        orderId: null,
        placedTotalCents: null,
        failure: null,
      },
    ],
    totalCents: 1900,
    budgetCents: null,
    overBudgetCents: 0,
    expiresAt: "2026-12-26T12:30:00Z",
  },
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

const proposeRequest = (dto: object = { userId: "someone-else", request: "pizza for two" }) =>
  ({ body: Buffer.from(JSON.stringify({ dto })), user: customer }) as any;

const proposalRequest = () =>
  ({
    params: { id: "prop-1" },
    query: { userId: "someone-else" },
    body: Buffer.from(JSON.stringify({ userId: "someone-else" })),
    user: customer,
  }) as any;

const confirmRequest = () =>
  ({
    params: { id: "prop-1" },
    body: Buffer.from(
      JSON.stringify({
        dto: {
          userId: "someone-else",
          orders: [
            { restaurantId: "rest-1", orderType: "TAKEAWAY", slotStartEpochMs: "1798311600000" },
          ],
          customerName: "Ada",
        },
      }),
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
        "POST /suggestion/proposals",
        "GET /suggestion/proposals/:id",
        "POST /suggestion/proposals/:id/discard",
        "POST /suggestion/proposals/:id/confirm",
      ]),
    );
    for (const route of [
      new SuggestMenuItemRoute(),
      new SubmitFeedbackRoute(),
      new GetPastPositiveSuggestionsRoute(),
      new ProposeOrderRoute(),
      new GetProposalRoute(),
      new DiscardProposalRoute(),
      new ConfirmProposalRoute(),
    ]) {
      expect(route.authRole?.name).toBe(AuthRole.CUSTOMER.name);
    }
  });

  it.each([
    ["suggest", () => new SuggestMenuItemRoute().forward(suggestRequest())],
    ["feedback", () => new SubmitFeedbackRoute().forward(feedbackRequest())],
    ["past positives", () => new GetPastPositiveSuggestionsRoute().forward(positivesRequest())],
    ["propose", () => new ProposeOrderRoute().forward(proposeRequest())],
    ["get proposal", () => new GetProposalRoute().forward(proposalRequest())],
    ["discard proposal", () => new DiscardProposalRoute().forward(proposalRequest())],
    ["confirm proposal", () => new ConfirmProposalRoute().forward(confirmRequest())],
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

  it("propose stamps the caller's id and waits up to 45 s for the model", async () => {
    const spy = vi
      .spyOn(internalClient, "request")
      .mockResolvedValue(orderProposalResponseFromJson(PROPOSAL_JSON));
    const wanted = { request: "pizza", cuisines: ["PIZZA"], lat: 44.1, lng: 12.2, budgetCents: 2500 };

    await new ProposeOrderRoute().forward(proposeRequest({ userId: "someone-else", ...wanted }));

    const [uri, method, body, , , timeoutMs] = spy.mock.calls[0];
    expect(uri).toBe("http://suggestion-service/suggestion/proposals");
    expect((method as any).name).toBe("POST");
    expect(JSON.parse(body).dto).toMatchObject({ userId: "cust-1", ...wanted });
    expect(timeoutMs).toBe(45_000);
  });

  it("reading a proposal uses the caller's id, whatever the query string says", async () => {
    const spy = vi
      .spyOn(internalClient, "request")
      .mockResolvedValue(orderProposalResponseFromJson(PROPOSAL_JSON));

    await new GetProposalRoute().forward(proposalRequest());

    expect(spy.mock.calls[0][0]).toBe(
      "http://suggestion-service/suggestion/proposals/prop-1?userId=cust-1",
    );
    expect((spy.mock.calls[0][1] as any).name).toBe("GET");
  });

  it("discarding a proposal uses the caller's id, with any body or none", async () => {
    const spy = vi
      .spyOn(internalClient, "request")
      .mockResolvedValue(orderProposalResponseFromJson(PROPOSAL_JSON));

    await new DiscardProposalRoute().forward(proposalRequest());
    await new DiscardProposalRoute().forward({ ...proposalRequest(), body: undefined });

    expect(spy).toHaveBeenCalledTimes(2);
    for (const [uri, method, body] of spy.mock.calls) {
      expect(uri).toBe("http://suggestion-service/suggestion/proposals/prop-1/discard");
      expect((method as any).name).toBe("POST");
      expect(JSON.parse(body)).toEqual({ userId: "cust-1" });
    }
  });

  it("confirm stamps the caller's id and waits up to 30 s for the orders", async () => {
    const spy = vi
      .spyOn(internalClient, "request")
      .mockResolvedValue(orderProposalResponseFromJson(PROPOSAL_JSON));

    await new ConfirmProposalRoute().forward(confirmRequest());

    const [uri, method, body, , , timeoutMs] = spy.mock.calls[0];
    expect(uri).toBe("http://suggestion-service/suggestion/proposals/prop-1/confirm");
    expect((method as any).name).toBe("POST");
    expect(JSON.parse(body).dto).toMatchObject({
      userId: "cust-1",
      orders: [{ restaurantId: "rest-1", orderType: "TAKEAWAY", slotStartEpochMs: "1798311600000" }],
      customerName: "Ada",
    });
    expect(timeoutMs).toBe(30_000);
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

    it("for a proposal", async () => {
      vi.spyOn(internalClient.axiosClient, "post").mockResolvedValue({
        status: 200,
        data: PROPOSAL_JSON,
      });

      const res = mockResponse();
      await new ProposeOrderRoute().respond(proposeRequest(), res, () => {});

      expect(res.status).toHaveBeenCalledWith(200);
      expect(JSON.parse(res.body)).toEqual(JSON.parse(PROPOSAL_JSON));
    });

    it("for a confirmed proposal", async () => {
      const proposal = JSON.parse(PROPOSAL_JSON);
      proposal.result.status = "CONFIRMED";
      Object.assign(proposal.result.orders[0], {
        status: "PLACED",
        orderId: "order-1",
        placedTotalCents: 2000,
      });
      vi.spyOn(internalClient.axiosClient, "post").mockResolvedValue({
        status: 200,
        data: JSON.stringify(proposal),
      });

      const res = mockResponse();
      await new ConfirmProposalRoute().respond(confirmRequest(), res, () => {});

      expect(res.status).toHaveBeenCalledWith(200);
      expect(JSON.parse(res.body)).toEqual(proposal);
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
