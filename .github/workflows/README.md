# Plataforma de vehículos

Catálogo público de vehículos con panel administrativo privado.
Backend: Java 21 + Spring Boot. Frontend: Next.js + TypeScript + Tailwind. Base: PostgreSQL.

## Desarrollo local

1. Copiar `.env.example` a `.env` y completar las contraseñas.
2. Levantar la base: `docker compose up -d`
3. Backend (desde `backend/`): `.\mvnw.cmd "-Dspring-boot.run.profiles=dev" spring-boot:run`
4. Frontend (desde `frontend/`): `npm install` y `npm run dev`
5. Si cambia la configuración de roles de base de datos, resetear con `docker compose down -v` (borra los datos, solo en desarrollo).

Detener la base conservando los datos: `docker compose down`
Borrar también los datos (solo desarrollo): `docker compose down -v`