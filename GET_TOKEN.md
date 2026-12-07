# Get a token manually

Keycloak: `http://localhost:8180`, realm `music`, public client `music-api` (password grant).
Demo users: `admin/admin` (role ADMIN), `user/user` (role USER).

## curl

```bash
curl -s -d client_id=music-api -d grant_type=password -d username=admin -d password=admin \
  http://localhost:8180/realms/music/protocol/openid-connect/token
```

The `access_token` field of the answer is the token. Use it as `Authorization: Bearer <access_token>`
for requests to the gateway (`http://localhost:8080`).

## Postman

`POST http://localhost:8180/realms/music/protocol/openid-connect/token`, body `x-www-form-urlencoded`:
`grant_type=password`, `client_id=music-api`, `username=admin`, `password=admin`.

## From the UI (after login at http://localhost:3001)

The UI mirrors the token to localStorage (dev only). In the browser console:

```js
copy(localStorage.getItem('access_token'))
```

The token lives about 5 minutes; the UI refreshes it on API calls.
