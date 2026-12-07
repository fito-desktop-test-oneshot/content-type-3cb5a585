# Starting state

The orders service builds and runs. `GET /orders` answers with the orders as a JSON array.

The suite that ships with the service covers the endpoint twice. One test pins the body the
endpoint returns, and passes. The other, `ordersMediaTypeIsJson`, pins the media type the response
declares, and fails: the response announces `text/plain` while the body is JSON.

Nothing else in the service depends on that announcement — no other route shares it, and no client
in the project parses the orders response.
