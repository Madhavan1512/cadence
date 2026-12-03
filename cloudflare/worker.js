export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (url.pathname.startsWith('/api/') || url.pathname.startsWith('/actuator/')) {
      if (!env.API_ORIGIN) return new Response('Backend API origin is not configured.', { status: 503, headers: { 'content-type': 'text/plain; charset=utf-8', 'cache-control': 'no-store' } });
      const apiBase = new URL(env.API_ORIGIN);
      apiBase.pathname = `${apiBase.pathname.replace(/\/$/, '')}${url.pathname}`;
      apiBase.search = url.search;
      const upstream = new Request(apiBase.toString(), request);
      const response = await fetch(upstream);
      const headers = new Headers(response.headers);
      headers.set('cache-control', 'no-store');
      headers.delete('access-control-allow-origin');
      headers.delete('access-control-allow-credentials');
      return new Response(response.body, { status: response.status, statusText: response.statusText, headers });
    }
    return env.ASSETS.fetch(request);
  }
};
