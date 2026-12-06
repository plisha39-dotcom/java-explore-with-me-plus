# Explore With Me Plus

Учебный проект курса «Java-разработчик» (Яндекс Практикум): сервис для публикации
и поиска мероприятий с возможностью оставлять заявки на участие.

## Дополнительная функциональность (этап 3)

**Комментарии к событиям.**

Ссылка на Pull Request: https://github.com/plisha39-dotcom/java-explore-with-me-plus/pull/20

Комментарий создаётся автором в состоянии `PENDING`, админ публикует его через
`PATCH /admin/comments/{commentId}`, после чего комментарий появляется в публичной
выдаче события. Ветка: `feature`.

Коллекция Postman с тестами функциональности: `postman/feature.json`.

## Стек

- Java 21, Spring Boot 3.3
- Spring Data JPA, Hibernate, PostgreSQL 16
- Maven, Docker Compose
- Postman / newman (API-тесты)

## Модули

| Модуль | Назначение | Порт |
|---|---|---|
| `stats/stats-server` | сервис статистики просмотров | 9090 |
| `stats/stats-client` | HTTP-клиент статистики | — |
| `stats/stats-dto` | общие DTO статистики | — |
| `main-service` | основной сервис | 8080 |

## Запуск

```bash
mvn clean package
docker compose up -d --build
```

Сервисы поднимутся вместе с базами: основной сервис — `http://localhost:8080`,
статистика — `http://localhost:9090`.

## Тесты

API-тесты (нужен запущенный сервис):

```bash
newman run postman/feature.json
```

Юнит- и интеграционные тесты:

```bash
mvn test
```
