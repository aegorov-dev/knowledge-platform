# Развёртывание демо на VDS

Демо будет доступно по адресу `https://yexu.ink/demo/`. Docker публикует UI
только на `127.0.0.1:18088`; PostgreSQL, Kafka и Java-сервисы доступны только
внутри сети Compose. Nginx на хосте принимает HTTPS и проксирует UI и API.

## Подготовка

На сервере firstvds нужны Docker Engine и Compose plugin. Создайте каталог
`/home/deploy/knowledge-platform-demo`, скопируйте в него содержимое этой ветки и
создайте файл окружения `deploy/.env.vds` с отдельным длинным паролем БД.
Файл окружения не добавлять в Git.

Для первого запуска:

```sh
docker compose --env-file deploy/.env.vds -f compose.vds.yaml build
docker compose --env-file deploy/.env.vds -f compose.vds.yaml up -d
```

Проверьте запуск командами `docker compose ... ps` и
`docker compose ... logs --tail=100`. Дождитесь healthy для PostgreSQL,
document-service и rag-service.

## Nginx

Добавьте содержимое `deploy/nginx-demo-locations.conf` внутрь HTTPS `server`
блока сайта `yexu.ink`, проверьте конфигурацию `nginx -t` и перечитайте её
командой `systemctl reload nginx`. После этого проверьте `/demo/` и создание
временного аккаунта на `https://yexu.ink/demo/`.

## Обслуживание

Остановка: `docker compose --env-file deploy/.env.vds -f compose.vds.yaml down`.
Удаление также данных БД и загруженных файлов: добавьте `-v` только если
действительно нужно полностью очистить демо. Контейнеры ограничены по памяти;
проверьте фактическое потребление после запуска на сервере с 1.8 GiB RAM.
