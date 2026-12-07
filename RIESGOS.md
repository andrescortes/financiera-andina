# Riesgos técnicos — DS-BE-20261119-d6n4

Escala: Probabilidad (B/M/A) · Impacto (B/M/A).

| # | Riesgo | Prob. | Impacto | Mitigación | Estado |
|---|---|---|---|---|---|
| R-1 | Deriva entre el saldo materializado y la suma de movimientos | M | A | Actualizar saldo y movimiento en la misma transacción; job de conciliación periódico; prueba que compara ambos | Conciliación pendiente |
| R-2 | Fila caliente: 120 TPS sobre una cuenta empresarial serializan el `UPDATE` de saldo | M | A | UPDATE atómico corto, sin llamadas externas en la transacción; medir en Slice 4; si no alcanza, subcuentas o colas por cuenta | Medido: p95 883 ms a ~97 TPS en local; falta probar 120 TPS y RCI lenta |
| R-3 | Agregación mensual del GMF en cuentas exentas con mucho movimiento | M | M | Índice por cuenta/fecha; acumulado mensual materializado si el p95 lo exige | Aceptado |
| R-4 | La RCI tarda o cae (p99 8 s, 503 fuera de horario) y agota el pool | A | A | Nunca llamar a la RCI dentro de una transacción; timeout < 3 s; conciliación por `GET /rci/v1/ordenes/{ref}` | Mitigado (D-13/D-15) |
| R-5 | Débito local sin orden en la RCI (o al revés) tras un timeout | M | A | Referencia estable derivada del id; estado PENDIENTE hasta confirmar; reverso al rechazar | Mitigado (D-14/D-15) |
| R-6 | PII (documentos, cuentas) en texto plano en BD y logs | M | A | Hoy solo últimos 4 dígitos en logs; logs y 	oString enmascarados; falta cifrado en reposo | Parcial |
| R-7 | Saldo base sintético de 4401-0004 en el seed no refleja los ~1,9 M de movimientos reales | B | M | Documentado; no usar el seed como evidencia de rendimiento real | Aceptado |
| R-8 | Migraciones Flyway sobre datos existentes (bloqueos, no reversibles) | B | A | Migraciones aditivas, probadas con Testcontainers; `validate` evita deriva del esquema | Mitigado |
| R-9 | Confianza total en `X-Documento-Cliente` | B | A | Solo exponer el servicio detrás del gateway; red interna/mTLS | Supuesto S-1 |
| R-10 | Rechazos 422 sin trazas persistidas | M | B | Registrar métrica/log sin PII; persistir si auditoría lo exige | Aceptado |
| R-11 | Un 4xx inesperado de la RCI se trata como sin respuesta y se reintenta indefinidamente | B | M | Limitar intentos y alertar; hoy solo log sin PII | Abierto |
| R-12 | Conciliador de una sola instancia; varias instancias duplican llamadas a la RCI | B | B | El bloqueo de fila evita doble reverso; la RCI deduplica por referencia | Aceptado |
| R-13 | El cliente puede ver PENDIENTE hasta ~1 min | M | B | Consultar GET /transferencias/{id}; documentado | Aceptado |
