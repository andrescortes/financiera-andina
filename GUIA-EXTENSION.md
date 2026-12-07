# Guía de extensión: `GET /cuentas/{numero}/movimientos`

Objetivo: que la app muestre el extracto de una cuenta. Sigue el flujo de dependencias de la Clean Architecture: entry point → caso de uso → puerto (modelo) ← adaptador.

## 0. Antes de empezar
- `docker compose up -d` y `gradlew test` en verde.
- Referencia a imitar: `GET /cuentas/{numero}/saldo` (`ConsultarSaldoUseCase`, `TransferenciaController.saldo`).

## 1. Dominio (`domain/model`)
1. En `MovimientoRepository` agrega: `List<Movimiento> buscarPorCuenta(String cuenta, Instant desde, Instant hasta, int limite, Long cursorId);`
2. Paginación estable: ordena por `fecha DESC, id DESC` y usa cursor (no `OFFSET`), para no degradar con ~1,9 M de filas.

## 2. Caso de uso (`domain/usecase`)
1. Crea `usecase/cuenta/ConsultarMovimientosUseCase` (el nombre debe terminar en `UseCase`; `UseCasesConfig` lo registra solo).
2. Inyecta `CuentaRepository` y `MovimientoRepository`. Verifica que la cuenta sea del cliente; si no, lanza `RecursoNoEncontradoException` (404, igual que el saldo).
3. Limita `limite` (por ejemplo máx. 100) y lanza `SolicitudInvalidaException` si es inválido.
4. Prueba unitaria con `Fakes.Cuentas`/`Fakes.Movimientos` (`domain/usecase/src/test/.../Fakes.java`): agrega el método al fake.

## 3. Adaptador (`infrastructure/driven-adapters/jpa-repository`)
1. `MovimientoJpaRepository`: consulta derivada o `@Query` con `LIMIT` y filtro por cursor, usando el índice por cuenta y fecha (si no existe, crea la migración `V2__indice_movimientos.sql`; nunca edites `V1`).
2. Implementa el método en `MovimientoRepositoryAdapter` mapeando entidad → modelo.
3. IT en `MovimientoRepositoryAdapterIT` (Testcontainers): orden, cursor, límites y cuenta sin movimientos.

## 4. Entry point (`infrastructure/entry-points/api-rest`)
1. En `TransferenciaController` (o un controlador nuevo) agrega `@GetMapping("/cuentas/{numero}/movimientos")` con `@PathVariable("numero")` (el nombre explícito es obligatorio: el proyecto no compila con `-parameters`), `X-Documento-Cliente` y parámetros `limite`, `cursor`.
2. Respuesta en snake_case con `@JsonProperty` (`fecha_movimiento`, etc.). No expongas documentos completos.
3. Los errores ya los traduce `ManejadorErrores`; solo agrega un caso si creas una excepción nueva.
4. Prueba con MockMvc siguiendo `TransferenciaControllerTest`.

## 5. Verificación
1. `gradlew test` (corre `validateStructure` y `ArchitectureTest`; no los modifiques).
2. Arranca con perfil `seed` y prueba con curl: `curl -H "X-Documento-Cliente: CC 1017224590" "http://localhost:8080/cuentas/4401-0002/movimientos?limite=20"`.
3. Actualiza README (endpoint) y DECISIONES.md (paginación por cursor).

## Errores comunes
- Lógica en el controlador: debe vivir en el caso de uso.
- `OFFSET` en tablas grandes: reproduce la lentitud del incidente.
- Registrar documentos o números de cuenta completos en logs.

## Añadir un escenario al simulador de la RCI
1. Crea `wiremock/mappings/<nombre>.json` con `request` que filtre por `cuenta_destino` (prioridad < 10 para ganar al caso por defecto).
2. `docker compose up -d --force-recreate rci-simulador`.
3. Si la RCI devuelve un código nuevo, mapéalo en `RciHttpClient` y agrega un caso en `RciHttpClientContractTest`; un código desconocido queda PENDIENTE.
