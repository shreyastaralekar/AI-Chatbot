# AI Mentor

AI Mentor is a Java 21 and Spring Boot 3.5.16 web application with streamed chat, MySQL conversation history, and account settings. Spring AI 1.1.8 connects to Gemini. An optional OpenRouter adapter provides another text model.

## Local setup

1. Install a Java 21 JDK and MySQL 8. Create an empty database named `ai_chatbot` and a dedicated database user.
2. Copy `.env.example` to `.env`. Set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `GEMINI_API_KEY`, and a unique `APP_TOKEN_SECRET`. Keep `.env` outside source control and shared ZIP files.
3. Run `./mvnw spring-boot:run` (Windows: `mvnw.cmd spring-boot:run`). Open `http://localhost:8080` and create an account.
4. Run `./mvnw verify` to compile, exercise the authenticated chat endpoints with a stub model and in-memory database, and package the JAR.

For an existing database, back up the schema and verify the update on a disposable copy before starting this release. It adds nullable `request_id` and `state` columns to chat history. Previous rows are read as completed. Check that existing sessions have the correct `user_id` for their recorded owner.

## Operation

- Set `OPENROUTER_API_KEY` to add OpenRouter. In Auto mode the app can send the prompt and recent context to another configured provider. Selecting a specific provider keeps the request with that provider. OpenRouter defaults to requesting endpoints that deny data collection.
- Set `CHAT_RETENTION_DAYS` to enable daily cleanup. A value of zero disables automatic deletion. Users can export their data and delete conversations under Account Settings.
- Legacy security-question recovery is disabled by default. Verified email recovery requires a separate integration. Enable `LEGACY_RECOVERY_ENABLED=true` only in an isolated development instance if you need to exercise the old flow.
- For HTTPS deployments, use the `prod` profile, keep secure cookies enabled, and supply database and model credentials through your secret manager. Set `DDL_AUTO=validate` once your database schema has been prepared. The application does not ship a production deployment or a migration runner.
