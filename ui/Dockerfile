# Static UI (Module 8): plain HTML + JS (keycloak-js is in public/vendor), no build step.
FROM nginx:1.27-alpine

COPY ui/nginx.conf /etc/nginx/conf.d/default.conf
COPY ui/public /usr/share/nginx/html

EXPOSE 80
