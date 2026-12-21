# Dreamoria Roleplay & Chat Sessions

The Roleplay page is available at `/roleplay.html` and from the Home and World Manager navigation.

## What it does

- Creates persistent roleplay sessions linked to saved Dreamoria characters.
- Stores each user's message and each character reply in the database.
- Restores the conversation after refresh or reopening the session.
- Keeps separate stories/scenarios for the same character.
- Deletes a session and its messages together.
- Uses the selected character's biography, personality, backstory, abilities, role and scenario as roleplay context.

## Enable AI character replies

The backend uses an OpenAI-compatible Chat Completions endpoint. Configure these environment variables on the Dreamoria server (Render: Service → Environment), then redeploy/restart:

| Variable | Example | Purpose |
|---|---|---|
| `DREAMORIA_AI_BASE_URL` | `https://api.openai.com/v1` | Provider API base URL |
| `DREAMORIA_AI_API_KEY` | provider secret key | Secret API key |
| `DREAMORIA_AI_MODEL` | `gpt-4o-mini` | Chat model name |

For another provider, set its OpenAI-compatible base URL, key and model name. Keep the API key only in server environment variables; do not put it in frontend HTML or commit it to GitHub.

If the key is not configured, Dreamoria still saves the user's message and displays a clear setup warning, but the character cannot generate a reply yet.

## Database

Spring Boot JPA creates/updates the `roleplay_sessions` and `roleplay_messages` tables using the existing non-destructive `spring.jpa.hibernate.ddl-auto=update` setting. No existing character/world tables are replaced.
