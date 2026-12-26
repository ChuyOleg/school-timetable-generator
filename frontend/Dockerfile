# Stage 1
FROM node:18.12.1-alpine AS build

WORKDIR /usr/src/app

COPY package.json package-lock.json ./

RUN npm install

COPY . .

RUN npm run build

 # Stage 2

FROM nginx:1.17.1-alpine

RUN apk add --no-cache jq

COPY nginx.conf /etc/nginx/nginx.conf

COPY --from=build /usr/src/app/dist/frontend /usr/share/nginx/html

COPY docker-entrypoint.sh /usr/local/bin/school-scheduler-entrypoint.sh
RUN chmod +x /usr/local/bin/school-scheduler-entrypoint.sh

ENTRYPOINT ["/usr/local/bin/school-scheduler-entrypoint.sh"]
CMD ["nginx", "-g", "daemon off;"]
