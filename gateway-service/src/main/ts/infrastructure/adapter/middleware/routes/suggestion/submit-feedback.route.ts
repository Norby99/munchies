import { Request, RequestHandler, Response } from "express";
import {
  AuthRole,
  ErrorResponse,
  HttpMethod,
} from "munchies-commons/kotlin/commons-modules";
import {
  SubmitFeedbackAPI,
  SubmitFeedbackRequest,
  SubmitFeedbackResponse,
} from "munchies-suggestion-service-shared/kotlin/suggestion-modules";
import { AuthedRequest } from "../../auth";
import { request } from "../internal-client";
import { fillPath } from "../routes";
import { SimpleRoute } from "../simple-route";

/**
 * `POST /suggestion/{id}/feedback`: a customer accepts, rejects or rates a suggestion they received.
 * The user id always comes from the JWT, so suggestion-service only records feedback of the user the
 * suggestion was made for, and answers 404 for anyone else's.
 */
export class SubmitFeedbackRoute
  extends SubmitFeedbackAPI<SubmitFeedbackResponse | ErrorResponse>
  implements SimpleRoute<SubmitFeedbackResponse>
{
  constructor() {
    super();
    let api: SubmitFeedbackAPI = this;

    this.path = api.getPath();
    this.method = api.getMethod();
    this.authRole = api.getRequiredAuthRole();
  }

  path: string;
  method: HttpMethod;
  authRole: AuthRole | null;

  async submitFeedback(
    id: string,
    req: SubmitFeedbackRequest,
  ): Promise<SubmitFeedbackResponse | ErrorResponse> {
    const uri = process.env.SUGGESTION_SERVICE_URL;
    if (!uri)
      return Promise.resolve(
        new ErrorResponse("Missing Suggestion Service URL", 500),
      );

    // No LLM call behind this endpoint: the default upstream timeout applies.
    return request<SubmitFeedbackResponse>(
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
    ) => Promise<SubmitFeedbackResponse | ErrorResponse>;
    respond: RequestHandler;
  } = {
    forward: async (req: AuthedRequest) => {
      try {
        // The user id always comes from the JWT: any userId sent by the client is overwritten.
        const feedbackReq = this.parseRequest(String(req.body)).addId(
          req.user!!.id,
        );
        return this.submitFeedback(req.params.id, feedbackReq);
      } catch (err: any) {
        return new ErrorResponse(
          "SubmitFeedback forward: \n" + String(err),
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
