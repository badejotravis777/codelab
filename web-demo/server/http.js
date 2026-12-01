// Small helpers shared by the server functions in ../api.
//
// Each file in api/ becomes one server function on Vercel. Vercel calls it with Node's standard
// request and response objects, so only those are used here: the same code also runs in the local
// development server (dev-server.js) without Vercel.

/** An error whose message is safe and useful to show to the person who made the request. */
export class ApiError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

async function readJson(req) {
  // On Vercel the body has already been read and parsed into req.body.
  if (req.body !== undefined && req.body !== null) {
    return typeof req.body === 'string' ? JSON.parse(req.body || '{}') : req.body;
  }
  let text = '';
  for await (const chunk of req) {
    text += chunk;
    if (text.length > 256 * 1024) throw new ApiError(413, 'The request is too large.');
  }
  return text ? JSON.parse(text) : {};
}

function send(res, status, body) {
  res.statusCode = status;
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  res.setHeader('Cache-Control', 'no-store');
  res.end(JSON.stringify(body));
}

/**
 * Wraps a handler: checks the HTTP method, parses the JSON body, and turns the result into a JSON
 * answer. Expected problems (ApiError) are shown to the user; anything else is logged and hidden.
 */
export function route(method, handler) {
  return async function handle(req, res) {
    try {
      if (req.method !== method) throw new ApiError(405, `This address only accepts ${method} requests.`);
      let body;
      try {
        body = await readJson(req);
      } catch (error) {
        throw error instanceof ApiError ? error : new ApiError(400, 'The request was not valid JSON.');
      }
      send(res, 200, await handler({ req, body }));
    } catch (error) {
      if (error instanceof ApiError) {
        send(res, error.status, { error: error.message });
      } else {
        console.error(error);
        send(res, 500, { error: 'Something went wrong on the server. Please try again in a minute.' });
      }
    }
  };
}
