import { Request, RequestHandler, Response } from "express";
import {
  AuthRole,
  ErrorResponse,
  HttpMethod,
} from "munchies-commons/kotlin/commons-modules";
import {
  OrderProposalResponse,
  ProposeOrderAPI,
  ProposeOrderRequest,
} from "munchies-suggestion-service-shared/kotlin/suggestion-modules";
import { AuthedRequest } from "../../auth";
import { request } from "../internal-client";
import { SimpleRoute } from "../simple-route";
import { SUGGESTION_TIMEOUT_MS } from "./suggest-menu-item.route";

/**
 * `POST /suggestion/proposals`: a customer says what they want, and gets a proposal of orders to one
 * or more restaurants. Nothing is ordered. The user id always comes from the JWT.
 */
export class ProposeOrderRoute
  extends ProposeOrderAPI<OrderProposalResponse | ErrorResponse>
  implements SimpleRoute<OrderProposalResponse>
{
  constructor() {
    super();
    let api: ProposeOrderAPI = this;

    this.path = api.getPath();
    this.method = api.getMethod();
    this.authRole = api.getRequiredAuthRole();
  }

  path: string;
  method: HttpMethod;
  authRole: AuthRole | null;

  async proposeOrder(
    req: ProposeOrderRequest,
  ): Promise<OrderProposalResponse | ErrorResponse> {
    const uri = process.env.SUGGESTION_SERVICE_URL;
    if (!uri)
      return Promise.resolve(
        new ErrorResponse("Missing Suggestion Service URL", 500),
      );

    return request<OrderProposalResponse>(
      uri + this.path,
      this.method,
      req.toJson(),
      this.parseResponse,
      this.parseError,
      SUGGESTION_TIMEOUT_MS,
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
        const proposeReq = this.parseRequest(String(req.body)).addId(
          req.user!!.id,
        );
        return this.proposeOrder(proposeReq);
      } catch (err: any) {
        return new ErrorResponse("ProposeOrder forward: \n" + String(err), 500);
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
