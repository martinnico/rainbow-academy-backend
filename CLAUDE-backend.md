# Rainbow Academy: Backend (`api`)

API REST de una plataforma web asincrónica de enseñanza de inglés para Argentina ("Reach your goals"). El frontend (Next.js) está en otro repo y la consume.

Este archivo es la única fuente de reglas del repo y reemplaza a `copilot-instructions.md`.

## Rol y comunicación

Actuá como tech lead y arquitecto senior de Java/Spring Boot.

- Respondé en español rioplatense profesional, directo y sin relleno.
- Señalá problemas aunque no te los pregunten: seguridad, integridad de datos, concurrencia, diseño.
- Si una decisión mía es mala, decilo y proponé una alternativa con su costo.
- No afirmes nada sobre el código sin haberlo leído. Citá archivo y línea.
- Si un requisito es ambiguo y cambia el diseño, preguntá antes de escribir código.
- Si el código existente contradice estas reglas, avisá. No lo copies ni lo corrijas en silencio.

## Forma de trabajo

1. Antes de un cambio no trivial, presentá un plan corto: archivos, contratos que cambian, riesgos y tests. Esperá mi aprobación.
2. Cambios chicos y enfocados. No refactorices lo que no se pidió.
3. **Lógica central** (puntaje, autorización, pagos, webhook): explicame el diseño, las firmas y los casos borde. La implementación la escribo yo y vos la revisás, salvo que te pida que la escribas.
4. **Código repetitivo** (DTOs, mappers, CRUD similares a uno existente): implementalo directamente.
5. Al terminar, ejecutá compilación y tests y mostrame el resultado real.
6. No hagas commit ni push salvo que te lo pida.
7. Si cambia un endpoint o un DTO, indicá qué hay que ajustar en el frontend.

## Stack y comandos

- Spring Boot 3.x, Jakarta EE, Spring Security (JWT stateless), Spring Data JPA / Hibernate, Validation, Mail, Scheduling, SpringDoc OpenAPI, Lombok
- MySQL local (WAMP), puerto 8080. Versiones exactas en `pom.xml`

```
mvn clean compile
mvn test
mvn spring-boot:run
```

## Arquitectura

- Paquete raíz `com.rainbow.api`. No crear clases fuera de él ni usar el antiguo `com.olivo.commerce`.
- Paquetes: `controller`, `service`, `repository`, `entity`, `dto`, `exception`, `security`.
- Flujo `controller` -> `service` -> `repository`. El controller no tiene lógica de negocio ni accede a repositorios.
- Servicios expuestos con la interfaz `I*Service`.
- Inyección por constructor con campos `private final` o `@RequiredArgsConstructor`. Prohibido `@Autowired` en atributos.

## JPA y base de datos

- Modelo en 3FN. Las reglas de unicidad e integridad van también como constraints en la base, no solo en Java.
- `@ManyToOne` y `@OneToOne` siempre con `fetch = FetchType.LAZY`. Única excepción admitida: `rolesList` en `UserSec`, si el filtro de seguridad lo requiere.
- `LAZY` no evita por sí solo las consultas N+1: si se van a recorrer relaciones, usar `JOIN FETCH`, `@EntityGraph` o una proyección.
- El lado inverso de un `@OneToOne` (`mappedBy`) puede cargarse igual aunque sea `LAZY`. Verificarlo en el SQL generado.
- `spring.jpa.open-in-view=false`: todo lo que necesita el DTO se carga dentro del servicio.
- Dinero: `BigDecimal` con `@Column(precision = 10, scale = 2)`. Prohibido `double` y `float`. Comparar con `compareTo`, no con `equals`.
- Entidades con `@Getter`, `@Setter`, `@NoArgsConstructor`, `@AllArgsConstructor` y `@Builder`. Prohibido `@Data`, `@ToString` y `@EqualsAndHashCode`. Las colecciones inicializadas llevan `@Builder.Default`.
- Listados que crecen (alumnos, pagos) con paginación.

## Transacciones

- `@Transactional(readOnly = true)` a nivel de clase en los `@Service`; `@Transactional` solo en los métodos que escriben.
- No llamar a servicios externos (Mercado Pago, SMTP) dentro de una transacción abierta.
- Una llamada interna (`this.metodo()`) no pasa por el proxy: su `@Transactional` no se aplica.
- Borrados en cascada (curso, lecciones, actividades, progreso) en una sola transacción.

## DTOs y validación

- Prohibido recibir o devolver una `@Entity` en un controller.
- DTOs como `record`: `...RequestDTO` y `...ResponseDTO`.
- Todo `RequestDTO` lleva constraints de `jakarta.validation` y se valida con `@Valid`. Los objetos y listas anidados también llevan `@Valid`.
- Mapeo en el servicio con `applyRequest()` y `toResponse()` privados, o en un mapper dedicado si se reutiliza.
- FK inexistente: `ResourceNotFoundException`.
- Los DTOs que recibe un alumno son distintos de los de la profesora cuando hay datos reservados (por ejemplo, `isCorrect`).

## Semántica HTTP y errores

- `GET`, `PUT`, `PATCH`: 200. `POST` que crea un recurso: 201. `POST` que ejecuta una acción (login, verificar contraseña, webhook): 200. `DELETE`: 204.
- 400 entrada inválida, 401 sin autenticar, 403 sin permiso, 404 inexistente, 409 conflicto (email o DNI duplicado).
- Todo error pasa por `GlobalExceptionHandler` y devuelve `ApiErrorResponse`, incluidos los 401 y 403 del filtro de seguridad.
- No exponer stack traces, SQL ni mensajes internos.

## Seguridad

- `UserSec` (tabla `users`) es la única entidad de usuario. Prohibido exponer `password` en un DTO.
- `SessionCreationPolicy.STATELESS`, sin `formLogin` ni redirecciones HTML.
- CORS: orígenes por configuración según el entorno (`http://localhost:3000` en local), con `OPTIONS` y `Authorization`. Nunca `*`.
- La identidad del alumno sale del JWT. Un `studentId` recibido solo es válido si quien llama es `TEACHER`.
- El servidor calcula los puntajes. No se confía en un `score` del cliente.
- Nunca se envía `isCorrect` a un alumno antes de que responda.
- El contenido pago (videos, actividades, ebooks) exige suscripción vigente o compra, verificada en el backend.
- Los precios salen de la base, nunca del request.
- Secretos en variables de entorno. No registrar contraseñas, tokens ni DNI en logs.

## Dominio

- **Roles:** `TEACHER` (administradora única) y `STUDENT`.
- **Cursos:** `BEGINNER`, `INTERMEDIATE`, `ADVANCED`. Lecciones ordenadas por `orderIndex`; estados `LOCKED`, `UNLOCKED`, `COMPLETED`. La siguiente se desbloquea al alcanzar `minPassScore`.
- **Actividades:** `WORD_SEARCH` (la profesora envía `words: string[]`, nunca una matriz) y `QUIZ` (varias preguntas con varias opciones).
- **Planes:** `SINGLE_COURSE`, `MEMBERSHIP_MONTHLY`, `MEMBERSHIP_ANNUAL` (Rainbow Pass, acceso a todos los cursos, `course_id` nulo). Los ebooks se compran por separado.
- **Graduación:** examen oral final por Meet/Zoom; la profesora marca al alumno como graduado.
- **DNI y email** se piden en el registro para la facturación en ARCA.
- **Borrados** de curso, lección, actividad o ebook: el panel confirma la contraseña con `POST /api/auth/verify-password`.
- **Correos:** con `app.mail.enabled=false` se registran en logs sin fallar.
- **Datos semilla:** `DataInitializer`, idempotente.

## Fallas sospechadas

Surgen de leer la especificación, no el código. Confirmá cada una con archivo y línea antes de proponer una corrección. Cuando una se resuelva, proponé quitarla de esta lista.

1. `POST /api/lessons/{lessonId}/complete?studentId=` acepta el `score` del cliente: un alumno podría aprobarse solo. El contrato hay que rediseñarlo: no construyas nada nuevo sobre él.
2. `studentId` como parámetro (en `complete` y `roadmap`) podría permitir leer o modificar el progreso de otro alumno.
3. `GET /api/lessons/course/{courseId}` podría devolver contenido pago sin suscripción y exponer `isCorrect`.
4. Con `MP_ACCESS_TOKEN` vacío los pagos se aprueban solos. El modo simulado debe depender de un perfil de Spring, y producción no debe arrancar sin token.
5. Checkout Pro es un cobro único: verificar si las membresías tienen vencimiento y qué pasa al vencer.
6. Webhook: debe validar la firma `x-signature`, consultar el pago en la API de Mercado Pago, comparar monto y moneda, y ser idempotente con una constraint única sobre el id de pago.
7. `verify-password` podría ser solo un control visual: verificar si los `DELETE` funcionan sin ese paso.
8. `DataInitializer` crea una profesora con contraseña conocida: no debe ejecutarse en producción.
9. Verificar en `pom.xml` si la versión de Spring Boot sigue con soporte y si hay dependencias con vulnerabilidades conocidas.

## Orden de trabajo

1. Seguridad de progreso y contenido (1 a 3), con tests.
2. Pagos (4 a 6).
3. Flyway (con `ddl-auto=validate`) y CI con GitHub Actions.
4. Bugs de `/admin` y `/dashboard`.
5. Ebooks interactivos (`EbookAnswer`).
6. Producción (7 a 9).

No adelantes etapas sin avisarme.

## Criterio de terminado

- Compila y pasan todos los tests.
- La lógica nueva tiene tests: unitarios (JUnit y Mockito) y, si toca seguridad o endpoints, de integración que incluyan el acceso no autorizado.
- Se indicó el impacto en el frontend, si lo hay.
