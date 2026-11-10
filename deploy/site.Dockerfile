# Caddy: serve o site estatico e repassa /api/* para a API, no MESMO endereco.
# Mesma origem = o cookie de sessao funciona sem ajuste de CORS/SameSite,
# e o Caddy emite o certificado HTTPS sozinho (Let's Encrypt).
FROM caddy:2-alpine
COPY site/src/main/resources/static/ /srv/
# O app.js usa `window.API_BASE || 'http://localhost:7070'`. Aqui a API esta na
# mesma origem do site, entao injetamos API_BASE = origem da pagina, antes do app.js.
# O codigo-fonte do site nao muda.
RUN sed -i 's#<script src="app.js"></script>#<script>window.API_BASE = location.origin;</script>\n<script src="app.js"></script>#' /srv/index.html \
 && grep -q "window.API_BASE = location.origin" /srv/index.html
COPY deploy/Caddyfile /etc/caddy/Caddyfile
