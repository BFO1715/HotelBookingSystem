FROM nginx:stable-alpine

COPY nginx.conf /etc/nginx/nginx.conf
COPY start-nginx.sh /etc/nginx/start-nginx.sh
COPY index.html /srv/confab/
COPY css/styles.css /srv/confab/css/
COPY js/account.js js/api.js js/app.js js/auth.js js/booking.js /srv/confab/js/
COPY images/*.png /srv/confab/images/

# Keep Nginx's build-time PID and temporary files out of the runtime layer.
RUN --mount=type=tmpfs,target=/tmp test -s /etc/ssl/certs/ca-certificates.crt \
    && test -s /srv/confab/images/confab-hero.png \
    && test -s /srv/confab/images/dundee.png \
    && /bin/sh /etc/nginx/start-nginx.sh nginx -t

USER nginx
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=4s --start-period=5s --retries=3 \
    CMD wget -q -O /dev/null http://127.0.0.1:8080/health || exit 1

ENTRYPOINT ["/bin/sh", "/etc/nginx/start-nginx.sh"]
CMD ["nginx", "-g", "daemon off;"]
