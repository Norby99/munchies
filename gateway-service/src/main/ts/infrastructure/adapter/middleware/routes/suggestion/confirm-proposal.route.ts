import { Request, RequestHandler, Response } from "express";
import {
  AuthRole,
  ErrorResponse,
  HttpMethod,
} from "munchies-commons/kotlin/commons-modules";
import {
  ConfirmProposalAPI,
  ConfirmProposalRequest,
  OrderProposalResponse,
} from "munchies-suggestion-service-shared/kotlin/suggestion-modules";
import { AuthedRequest } from "../../auth";
import { request } from "../internal-client";
import { fillPath } from "../routes";
import { SimpleRoute } from "../simple-route";

// suggestion-service gives scheduler-service 15 s, and sends all the orders at once. Giving up before
// it answers would leave the customer not knowing which orders were placed.
const CONFIRMATION_TIMEOUT_MS = 30_000;

/**
 * `POST /suggestion/proposals/{id}/confirm`: a customer accepts orders of one of their proposals, and
 * they are really placed. A 200 means that they were sent: each order in the answer tells what became
 * of it. The user id always comes from the JWT.
 */
export class ConfirmProposalRoute
  extends ConfirmProposalAPI<OrderProposalResponse | ErrorResponse>
  implements SimpleRoute<OrderProposalResponse>
{
  constructor() {
    super();
    let api: ConfirmProposalAPI = this;

    this.path = api.getPath();
    this.method = api.getMethod();
    this.authRole = api.getRequiredAuthRole();
  }

  path: string;
  method: HttpMethod;
  authRole: AuthRole | null;

  async confirmProposal(
    id: string,
    req: ConfirmProposalRequest,
  ): Promise<OrderProposalResponse | ErrorResponse> {
    const uri = process.env.SUGGESTION_SERVICE_URL;
    if (!uri)
      return Promise.resolve(
        new ErrorResponse("Missing Suggestion Service URL", 500),
      );

    return request<OrderProposalResponse>(
      fillPath(uri + this.path, encodeURIComponent(id)),
      this.method,
      req.toJson(),
      this.parseResponse,
      this.parseError,
      CONFIRMATION_TIMEOUT_MS,
    );
  }

  private handler: {
    forward: (
      req: AuthedRequest,
    ) => Promise<OrderProposalResponse | ErrorResponse>;
    respond: RequestHandler;
  } = {
    forward: async (req: AuthedRequest) => {
      try {
        // The user id always comes from the JWT: any userId sent by the client is overwritten.
        const confirmReq = this.parseRequest(String(req.body)).addId(
          req.user!!.id,
        );
        return this.confirmProposal(req.params.id, confirmReq);
      } catch (err: any) {
        return new ErrorResponse("ConfirmProposal forward: \n" + String(err), 500);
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
