# Логи демо на firstvds

Подключитесь командой `ssh firstvds`, затем перейдите в каталог демо.

```sh
cd /home/deploy/knowledge-platform-demo
docker compose --env-file deploy/.env.vds -f compose.vds.yaml ps
docker compose --env-file deploy/.env.vds -f compose.vds.yaml logs --tail=100
docker compose --env-file deploy/.env.vds -f compose.vds.yaml logs -f --tail=100 rag-service
docker compose --env-file deploy/.env.vds -f compose.vds.yaml logs --since=30m indexing-service document-service
docker stats --no-stream
df -h
```

Для nginx на хосте при наличии прав администратора используйте
`sudo journalctl -u nginx --since '30 minutes ago'` и
`sudo tail -n 100 /var/log/nginx/error.log`.
Для выхода из просмотра в реальном времени нажмите Ctrl+C.
Логи могут содержать имена файлов и идентификаторы. Проверяйте их перед отправкой
третьим лицам. Не публикуйте файл окружения и вывод `docker compose config`.

# Наблюдаемость

На VDS включены JSON-логи Java в stdout и ротация Docker по 10 МиБ, до трёх
файлов на контейнер. Метрики Micrometer доступны на внутренних
`/actuator/prometheus` каждого Java-сервиса. Порты наружу не публикуются.
Содержимое документов, запросы пользователей, пароли и ключи не следует
добавлять в логи. Не включайте DEBUG для HTTP и Spring AI в продакшене.

## План

1. Проверить ротацию, свободный диск, JSON-логи и доступность метрик из сети
   Compose. Следить за ошибками индексации, HTTP 5xx, задержкой ответов,
   JVM heap, числом соединений БД и очередью Kafka.
2. При наличии ресурсов собирать метрики внешним Prometheus по защищённому
   каналу или агентом с remote write. На VDS с 1,8 ГиБ RAM пока не размещать
   полный стек Grafana, Loki и Tempo. Дашборды держать вне публичного доступа.
3. Добавить трассировку Micrometer Tracing и OpenTelemetry с выборкой,
   корреляцией trace ID в логах и закрытым collector. Измерять задержку и ошибки
   вызовов моделей, расход токенов и стоимость по моделям без записи промптов.
4. Настроить оповещения о недоступности, росте 5xx, заполнении диска,
   отставании Kafka и превышении бюджета OpenAI. Проверить доставку тестового
   оповещения и установить пороги по фактической нагрузке.
