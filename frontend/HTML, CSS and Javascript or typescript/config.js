// Browser-side connection defaults for the Library API.
//
// The current value points to the local Prism mock used for development. Prism
// listens on port 4010 and exposes the contract paths directly, so app.js appends
// paths such as `/auth/login` to this base URL. If you run another API server, set
// its base address here or change it in the website's Connection panel. Do not add
// an endpoint path such as `/books` here; that belongs to the individual request.
window.LIBRARY_API_CONFIG = {
  baseUrl: 'http://localhost:4010'
};
