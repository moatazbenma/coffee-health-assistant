// One small helper for every backend call.
// - Calls go to /api (Vite proxy in dev, nginx in Docker): same origin, no CORS.
// - Cookies (session + XSRF-TOKEN) are sent with credentials: 'include'.
// - For POST/PUT/PATCH/DELETE the XSRF-TOKEN cookie value is sent in the X-XSRF-TOKEN header.
// - Non-2xx responses throw an ApiError built from the contract error format.

export class ApiError extends Error {
  constructor(status, code, message, fieldErrors) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors || {};
  }
}

const UNSAFE_METHODS = ['POST', 'PUT', 'PATCH', 'DELETE'];

function readCookie(name) {
  const prefix = name + '=';
  const part = document.cookie.split('; ').find((c) => c.startsWith(prefix));
  return part ? decodeURIComponent(part.slice(prefix.length)) : null;
}

function fallbackMessage(status) {
  if (status === 401) return 'Please log in.';
  if (status === 403) return 'You are not allowed to do this.';
  if (status === 404) return 'Not found.';
  if (status >= 500) return 'The server is not available right now. Please try again later.';
  return 'Something went wrong (HTTP ' + status + ').';
}

export async function api(path, { method = 'GET', body } = {}) {
  const upper = method.toUpperCase();
  const headers = { Accept: 'application/json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (UNSAFE_METHODS.includes(upper)) {
    const token = readCookie('XSRF-TOKEN');
    if (token) headers['X-XSRF-TOKEN'] = token;
  }

  let response;
  try {
    response = await fetch('/api' + path, {
      method: upper,
      headers,
      credentials: 'include',
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError(0, 'NETWORK_ERROR', 'Cannot reach the server. Check your connection and try again.');
  }

  if (response.status === 204) return null;

  const text = await response.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = null;
    }
  }

  if (!response.ok) {
    const isErrorBody = data && typeof data === 'object';
    throw new ApiError(
      response.status,
      (isErrorBody && data.code) || 'HTTP_' + response.status,
      (isErrorBody && data.message) || fallbackMessage(response.status),
      isErrorBody ? data.fieldErrors : undefined,
    );
  }
  return data;
}

// Makes sure the XSRF-TOKEN cookie exists (and is fresh after login/register/logout).
export async function ensureCsrf() {
  return api('/auth/csrf');
}
