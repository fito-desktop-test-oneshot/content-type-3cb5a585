# Ticket ORD-214 — orders come back with the wrong content type

**Reporter:** Platform team
**Priority:** high
**Service:** orders

## What we see

Our client reads `GET /orders` expecting the orders as JSON. What comes back is announced as
`text/plain`, so the client's parser refuses the payload before it ever looks at it:

```text
$ curl -si localhost:7000/orders | head -3
HTTP/1.1 200 OK
Content-Type: text/plain
```

The payload itself looks right — every order is there, nothing is truncated or mangled. It is the
announcement that is wrong, and the announcement is what the client trusts.

## What we need

The response should describe what it actually carries, so a client can consume it without
guessing. Please take a look at the service and get the endpoint answering in a way its consumers
can use.

## Note

The service's suite already covers this endpoint, and it is not green right now. Start there.
