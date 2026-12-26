import { Request, RequestHandler, Response } from "express";
import {
  AuthRole,
  ErrorResponse,
  HttpMethod,
} from "munchies-commons/kotlin/commons-modules";
import {
  DiscardProposalAPI,
  DiscardProposalRequest,
  OrderProposalResponse,
} from "munchies-suggestion-service-shared/kotlin/suggestion-modules";
import { AuthedRequest } from "../../auth";
import { request } from "../internal-client";
import { fillPath } from "../routes";
import { SimpleRoute } from "../simple-route";

/**
 * `POST /suggestion/proposals/{id}/discard`: a customer turns down one of their proposals. The body
 * is ignored: the user id, all that suggestion-service needs, always comes from the JWT.
 */
export class DiscardProposalRoute
  extends DiscardProposalAPI<OrderProposalResponse | ErrorResponse>
  implements SimpleRoute<OrderProposalResponse>
{
  constructor() {
    super();
    let api: DiscardProposalAPI = this;

    this.path = api.getPath();
    this.method = api.getMethod();
    this.authRole = api.getRequiredAuthRole();
  }

  path: string;
  method: HttpMethod;
  authRole: AuthRole | null;

  async discardProposal(
    id: string,
    req: DiscardProposalRequest,
  ): Promise<OrderProposalResponse | ErrorResponse> {
    const uri = process.env.SUGGESTION_SERVICE_URL;
    if (!uri)
      return Promise.resolve(
        new ErrorResponse("Missing Suggestion Service URL", 500),
      );

    // No LLM call behind this endpoint: the default upstream timeout applies.
    return request<OrderProposalResponse>(
      fillPath(uri + this.path, encodeURIComponent(id)),
      this.method,
      req.toJson(),
      this.parseResponse,
      this.parseError,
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
        return this.discardProposal(
          req.params.id,
          new DiscardProposalRequest(req.user!!.id),
        );
      } catch (err: any) {
        return new ErrorResponse("DiscardProposal forward: \n" + String(err), 500);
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
