package ejemplo.talleres.motor;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.ClassUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * El motor de sincronizaciones (ADR 0005).
 * <ul>
 *   <li>Ejecuta las acciones de los conceptos y registra cada una como ocurrencia, con su flujo y su procedencia
 *       (ADR 0007), en la misma transacción que el cambio de estado del concepto.</li>
 *   <li>Cuando una ocurrencia queda confirmada, evalúa las reglas: empareja el «cuando» con las ocurrencias del mismo
 *       flujo, resuelve el «donde» con consultas a los conceptos y pide las acciones del «entonces».</li>
 *   <li>Cada disparo se ejecuta una sola vez por clave (ADR 0006).</li>
 * </ul>
 * Los valores viajan normalizados a JSON (textos, números, booleanos, mapas y listas), de modo que una variable ligada
 * en una acción se compara igual en otra.
 */
@Component
public class Motor {

    private static final TypeReference<Map<String, Object>> MAPA = new TypeReference<>() {};

    /** Un concepto registrado, con sus acciones y consultas por nombre. */
    private record Concepto(String nombre, Object implementacion, Map<String, Method> acciones,
                            Map<String, Method> consultas) {}

    /** Una ocurrencia leída del registro, con su entrada y su salida ya interpretadas. */
    private record Hecho(UUID id, String concepto, String accion, Map<String, Object> entrada,
                         Map<String, Object> salida) {}

    /** Una forma de cumplir el «cuando»: las variables ligadas y las ocurrencias usadas. */
    private record Coincidencia(Map<String, Object> ligas, List<UUID> ocurrencias) {}

    private record Espera(String concepto, String accion, CompletableFuture<Map<String, Object>> futuro) {}

    private final EntityManager em;
    private final JsonMapper json;
    private final ApplicationEventPublisher eventos;
    private final TransactionTemplate requerida;
    private final TransactionTemplate nueva;
    private final TransactionTemplate lectura;
    private final Map<String, Concepto> conceptos = new LinkedHashMap<>();
    private final List<Sincronizacion> reglas;
    private final Map<UUID, List<Espera>> esperas = new ConcurrentHashMap<>();
    private final int maximoPorFlujo;

    Motor(EntityManager em, JsonMapper json, ApplicationEventPublisher eventos, PlatformTransactionManager transacciones,
          List<Conceptos> registrados, List<Sincronizacion> reglas,
          @Value("${talleres.motor.maximo-ocurrencias-por-flujo:500}") int maximoPorFlujo) {
        this.maximoPorFlujo = maximoPorFlujo;
        this.em = em;
        this.json = json;
        this.eventos = eventos;
        this.requerida = new TransactionTemplate(transacciones);
        this.nueva = new TransactionTemplate(transacciones);
        this.nueva.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.lectura = new TransactionTemplate(transacciones);
        this.lectura.setReadOnly(true);
        registrados.forEach(r -> r.porNombre.forEach((nombre, impl) -> {
            if (conceptos.putIfAbsent(nombre, describir(nombre, impl)) != null) {
                throw new IllegalStateException("Concepto registrado dos veces: " + nombre);
            }
        }));
        this.reglas = List.copyOf(reglas);
        validar();
    }

    // ------------------------------------------------------------------ API

    /** Ejecuta una acción raíz (pedida desde afuera) en el flujo dado y devuelve su salida. */
    public Map<String, Object> ejecutar(UUID flujo, String concepto, String accion, Map<String, Object> entrada) {
        return requerida.execute(estado -> ejecutarYRegistrar(flujo, concepto, accion, normalizarMapa(entrada), null, null));
    }

    /** Evalúa las reglas que una ocurrencia puede completar. Es idempotente: se puede llamar más de una vez. */
    public void evaluar(UUID ocurrencia) {
        List<Hecho> flujo = lectura.execute(estado -> {
            Ocurrencia o = em.find(Ocurrencia.class, ocurrencia);
            if (o == null) {
                throw new IllegalArgumentException("Ocurrencia desconocida: " + ocurrencia);
            }
            return hechosDelFlujo(o.flujo());
        });
        UUID idDelFlujo = lectura.execute(estado -> em.find(Ocurrencia.class, ocurrencia).flujo());
        if (flujo.size() > maximoPorFlujo) {
            // El motor no detecta ciclos entre reglas: un presupuesto por flujo los corta con un error visible.
            throw new IllegalStateException("El flujo " + idDelFlujo + " superó " + maximoPorFlujo
                    + " ocurrencias: ¿hay reglas que se disparan en ciclo?");
        }
        Optional<Hecho> encontrado = flujo.stream().filter(h -> h.id().equals(ocurrencia)).findFirst();
        if (encontrado.isEmpty()) {
            return;   // una acción fallida no dispara reglas
        }
        Hecho nuevo = encontrado.get();
        for (Sincronizacion regla : reglas) {
            for (Coincidencia c : coincidencias(regla, nuevo, flujo)) {
                List<Map<String, Object>> marcos = resolverDonde(regla, c.ligas());
                for (int i = 0; i < marcos.size(); i++) {
                    disparar(regla, idDelFlujo, c, i, marcos.get(i));
                }
            }
        }
    }

    /** Evalúa todas las ocurrencias de un flujo hasta que ya no aparezcan nuevas. */
    public void evaluarFlujo(UUID flujo) {
        int antes = -1;
        List<UUID> ids = idsDelFlujo(flujo);
        while (ids.size() != antes) {
            antes = ids.size();
            ids.forEach(this::evaluar);
            ids = idsDelFlujo(flujo);
        }
    }

    /** La cadena causal de un flujo, en orden. */
    public List<Registro> registro(UUID flujo) {
        return lectura.execute(estado -> em.createQuery("""
                        select o from Ocurrencia o where o.flujo = :flujo order by o.registradaEn, o.id""", Ocurrencia.class)
                .setParameter("flujo", flujo)
                .getResultList().stream()
                .map(o -> new Registro(o.id(), o.concepto(), o.accion(), leer(o.entrada()),
                        o.salida() == null ? null : leer(o.salida()), o.regla(), o.estado(), o.falla(), o.registradaEn()))
                .toList());
    }

    /** Futuro que se completa con la entrada de la próxima ocurrencia de esa acción en el flujo, ya confirmada. */
    public CompletableFuture<Map<String, Object>> esperar(UUID flujo, String concepto, String accion) {
        var espera = new Espera(concepto, accion, new CompletableFuture<>());
        esperas.computeIfAbsent(flujo, k -> new CopyOnWriteArrayList<>()).add(espera);
        espera.futuro().whenComplete((r, e) -> esperas.computeIfPresent(flujo, (k, lista) -> {
            lista.remove(espera);
            return lista.isEmpty() ? null : lista;
        }));
        return espera.futuro();
    }

    /** Avisa a quien espera en un flujo que una regla falló. */
    public void notificarFalla(UUID flujo, Throwable causa) {
        esperas.getOrDefault(flujo, List.of()).forEach(e -> e.futuro().completeExceptionally(causa));
    }

    /**
     * Si alguna regla puede arrancar con esa acción sola: su «cuando» tiene un único patrón, la entrada trae todos los
     * campos que ese patrón usa y los valores literales coinciden (por ejemplo, el método y la ruta HTTP). Las reglas de
     * varios patrones (las que responden) necesitan que antes ocurra otra acción, así que no cuentan.
     */
    public boolean hayReglaPara(String concepto, String accion, Map<String, Object> entrada) {
        Map<String, Object> valores = normalizarMapa(entrada);
        return reglas.stream().filter(r -> r.cuando.size() == 1).map(r -> r.cuando.getFirst())
                .filter(p -> p.es(concepto, accion))
                .anyMatch(p -> p.entrada.entrySet().stream()
                        .allMatch(e -> valores.containsKey(e.getKey())
                                && (e.getValue() instanceof Variable
                                    || iguales(normalizar(e.getValue()), valores.get(e.getKey())))));
    }

    public List<String> nombresDeReglas() {
        return reglas.stream().map(Sincronizacion::nombre).toList();
    }

    // ------------------------------------------------------------------ ejecución

    private Map<String, Object> ejecutarYRegistrar(UUID flujo, String concepto, String accion,
                                                   Map<String, Object> entrada, String regla, String disparo) {
        Concepto c = concepto(concepto);
        Method m = c.acciones().get(accion);
        Map<String, Object> salida;
        try {
            salida = salidaDe(invocar(c.implementacion(), m, entrada));
            em.flush();   // un rechazo de la base (CHECK, UNIQUE) también es una falla de esta acción
        } catch (RuntimeException falla) {
            // La transacción de la acción se revierte; el intento y su falla quedan en una transacción nueva.
            nueva.executeWithoutResult(estado -> em.persist(
                    Ocurrencia.fallida(flujo, concepto, accion, escribir(entrada), regla, disparo, falla)));
            throw falla;
        }
        Ocurrencia o = new Ocurrencia(flujo, concepto, accion, escribir(entrada), escribir(salida), regla, disparo);
        em.persist(o);
        eventos.publishEvent(new CompletacionRegistrada(o.id(), flujo));
        avisarAlConfirmar(flujo, concepto, accion, entrada);
        return salida;
    }

    private void disparar(Sincronizacion regla, UUID flujo, Coincidencia c, int indice, Map<String, Object> marco) {
        String clave = regla.nombre + ":" + c.ocurrencias().stream().map(UUID::toString).sorted()
                .collect(Collectors.joining(",")) + (indice == 0 ? "" : "#" + indice);
        nueva.executeWithoutResult(estado -> {
            // SQL nativo: JPA no tiene «insertar si no existe»; ON CONFLICT lo resuelve sin excepción ni carrera.
            int insertadas = em.createNativeQuery("""
                            INSERT INTO motor.disparo (clave, regla, flujo, completaciones)
                            VALUES (:clave, :regla, :flujo, :completaciones)
                            ON CONFLICT (clave) DO NOTHING""")
                    .setParameter("clave", clave)
                    .setParameter("regla", regla.nombre)
                    .setParameter("flujo", flujo)
                    .setParameter("completaciones", c.ocurrencias().toString())
                    .executeUpdate();
            if (insertadas == 1) {
                for (Invocacion inv : regla.entonces) {
                    ejecutarYRegistrar(flujo, inv.concepto, inv.accion, normalizarMapa(resolver(inv.argumentos, marco)),
                            regla.nombre, clave);
                }
            }
        });
    }

    private Object invocar(Object implementacion, Method metodo, Map<String, Object> entrada) {
        Parameter[] parametros = metodo.getParameters();
        Object[] argumentos = new Object[parametros.length];
        if (parametros.length == 1 && Map.class.isAssignableFrom(parametros[0].getType())) {
            argumentos[0] = entrada;
        } else {
            for (int i = 0; i < parametros.length; i++) {
                argumentos[i] = json.convertValue(entrada.get(parametros[i].getName()),
                        json.constructType(parametros[i].getParameterizedType()));
            }
        }
        try {
            return metodo.invoke(implementacion, argumentos);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) {
                throw r;
            }
            throw new IllegalStateException(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private void avisarAlConfirmar(UUID flujo, String concepto, String accion, Map<String, Object> entrada) {
        if (!esperas.containsKey(flujo)) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                esperas.getOrDefault(flujo, List.of()).stream()
                        .filter(e -> e.concepto().equals(concepto) && e.accion().equals(accion))
                        .forEach(e -> e.futuro().complete(entrada));
            }
        });
    }

    // ------------------------------------------------------------------ cuando

    private List<Coincidencia> coincidencias(Sincronizacion regla, Hecho nuevo, List<Hecho> flujo) {
        Map<String, Coincidencia> unicas = new LinkedHashMap<>();
        for (int i = 0; i < regla.cuando.size(); i++) {
            PatronDeAccion patron = regla.cuando.get(i);
            Map<String, Object> ligas = patron.es(nuevo.concepto(), nuevo.accion())
                    ? unificar(patron, nuevo, Map.of()) : null;
            if (ligas == null) {
                continue;
            }
            List<PatronDeAccion> resto = new ArrayList<>(regla.cuando);
            resto.remove(i);
            List<UUID> usadas = new ArrayList<>(List.of(nuevo.id()));
            buscar(resto, 0, flujo, ligas, usadas, unicas);
        }
        return List.copyOf(unicas.values());
    }

    private void buscar(List<PatronDeAccion> resto, int k, List<Hecho> flujo, Map<String, Object> ligas,
                        List<UUID> usadas, Map<String, Coincidencia> encontradas) {
        if (k == resto.size()) {
            String firma = usadas.stream().map(UUID::toString).sorted().collect(Collectors.joining(","));
            encontradas.putIfAbsent(firma, new Coincidencia(ligas, List.copyOf(usadas)));
            return;
        }
        PatronDeAccion patron = resto.get(k);
        for (Hecho h : flujo) {
            if (usadas.contains(h.id()) || !patron.es(h.concepto(), h.accion())) {
                continue;
            }
            Map<String, Object> mas = unificar(patron, h, ligas);
            if (mas != null) {
                usadas.add(h.id());
                buscar(resto, k + 1, flujo, mas, usadas, encontradas);
                usadas.removeLast();
            }
        }
    }

    private Map<String, Object> unificar(PatronDeAccion patron, Hecho hecho, Map<String, Object> ligas) {
        Map<String, Object> l = unificar(patron.entrada, hecho.entrada(), ligas);
        return l == null ? null : unificar(patron.salida, hecho.salida(), l);
    }

    private Map<String, Object> unificar(Map<String, Object> patron, Map<String, Object> valores,
                                         Map<String, Object> ligas) {
        Map<String, Object> r = new HashMap<>(ligas);
        for (var e : patron.entrySet()) {
            if (!valores.containsKey(e.getKey())) {
                return null;
            }
            Object valor = valores.get(e.getKey());
            if (e.getValue() instanceof Variable variable) {
                if (r.containsKey(variable.nombre())) {
                    if (!iguales(r.get(variable.nombre()), valor)) {
                        return null;
                    }
                } else {
                    r.put(variable.nombre(), valor);
                }
            } else if (!iguales(normalizar(e.getValue()), valor)) {
                return null;
            }
        }
        return r;
    }

    // ------------------------------------------------------------------ donde

    private List<Map<String, Object>> resolverDonde(Sincronizacion regla, Map<String, Object> ligas) {
        List<Map<String, Object>> marcos = List.of(ligas);
        for (Object paso : regla.donde) {
            List<Map<String, Object>> siguientes = new ArrayList<>();
            for (Map<String, Object> marco : marcos) {
                if (paso instanceof PatronDeConsulta q) {
                    for (Map<String, Object> fila : consultar(q, normalizarMapa(resolver(q.entrada, marco)))) {
                        Map<String, Object> mas = unificar(q.salida, fila, marco);
                        if (mas != null) {
                            siguientes.add(mas);
                        }
                    }
                } else if (paso instanceof Sincronizacion.Calculo calculo) {
                    Map<String, Object> mas = new HashMap<>(marco);
                    mas.put(calculo.variable(), normalizar(calculo.funcion().apply(new Marco(marco))));
                    siguientes.add(mas);
                } else if (paso instanceof Sincronizacion.Ausencia ausencia) {
                    PatronDeConsulta q = ausencia.consulta();
                    if (consultar(q, normalizarMapa(resolver(q.entrada, marco))).isEmpty()) {
                        siguientes.add(marco);
                    }
                }
            }
            if (paso instanceof Sincronizacion.Reunion reunion) {
                // Todos los marcos se vuelven uno: las variables del «cuando» más la lista reunida.
                Map<String, Object> unico = new HashMap<>(ligas);
                unico.put(reunion.variable(), marcos.stream().map(m -> normalizar(resolver(reunion.forma(), m))).toList());
                siguientes = List.of(unico);
            }
            marcos = siguientes;
        }
        return marcos;
    }

    private List<Map<String, Object>> consultar(PatronDeConsulta q, Map<String, Object> entrada) {
        Concepto c = concepto(q.concepto);
        Object respuesta = invocar(c.implementacion(), c.consultas().get(q.consulta), entrada);
        Collection<?> filas = switch (respuesta) {
            case null -> List.of();
            case Optional<?> o -> o.map(List::of).orElse(List.of());
            case Collection<?> col -> col;
            default -> List.of(respuesta);
        };
        return filas.stream().map(f -> fila(f, q.consulta)).toList();
    }

    private Map<String, Object> fila(Object valor, String nombreConsulta) {
        if (valor instanceof Record r) {
            return componentes(r);
        }
        if (valor instanceof Map<?, ?> m) {
            return normalizarMapa(m);
        }
        Map<String, Object> f = new HashMap<>();
        f.put(nombreConsulta, normalizar(valor));
        return f;
    }

    private Object resolver(Object plantilla, Map<String, Object> marco) {
        return switch (plantilla) {
            case Variable v -> new Marco(marco).valor(v.nombre());
            case Map<?, ?> m -> {
                Map<String, Object> r = new LinkedHashMap<>();
                m.forEach((k, val) -> r.put(String.valueOf(k), resolver(val, marco)));
                yield r;
            }
            case null -> null;
            default -> plantilla;
        };
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> resolver(Map<String, Object> plantilla, Map<String, Object> marco) {
        return (Map<String, Object>) resolver((Object) plantilla, marco);
    }

    // ------------------------------------------------------------------ valores

    /** La salida de una acción: los componentes del registro devuelto, más «resultado» con el nombre del caso. */
    private Map<String, Object> salidaDe(Object resultado) {
        if (resultado == null) {
            return new LinkedHashMap<>();
        }
        if (resultado instanceof Record r) {
            Map<String, Object> salida = new LinkedHashMap<>();
            salida.put("resultado", r.getClass().getSimpleName());
            salida.putAll(componentes(r));
            return salida;
        }
        if (resultado instanceof Map<?, ?> m) {
            return normalizarMapa(m);
        }
        throw new IllegalStateException("Una acción devuelve un record, un mapa o nada: " + resultado.getClass());
    }

    private Map<String, Object> componentes(Record r) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (RecordComponent rc : r.getClass().getRecordComponents()) {
            try {
                Method acceso = rc.getAccessor();
                acceso.setAccessible(true);
                m.put(rc.getName(), normalizar(acceso.invoke(r)));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        return m;
    }

    private Object normalizar(Object valor) {
        return valor == null ? null : json.convertValue(valor, Object.class);
    }

    private Map<String, Object> normalizarMapa(Map<?, ?> mapa) {
        Map<String, Object> r = new LinkedHashMap<>();
        mapa.forEach((k, v) -> r.put(String.valueOf(k), normalizar(v)));
        return r;
    }

    private static boolean iguales(Object a, Object b) {
        if (a instanceof Number x && b instanceof Number y) {
            return new BigDecimal(x.toString()).compareTo(new BigDecimal(y.toString())) == 0;
        }
        return Objects.equals(a, b);
    }

    private String escribir(Map<String, Object> mapa) {
        return json.writeValueAsString(mapa);
    }

    private Map<String, Object> leer(String texto) {
        return json.readValue(texto, MAPA);
    }

    /** Solo las completadas: una regla reacciona a lo que ocurrió, no a lo que se intentó y falló. */
    private List<Hecho> hechosDelFlujo(UUID flujo) {
        return em.createQuery("""
                        select o from Ocurrencia o where o.flujo = :flujo and o.estado = 'completada'
                         order by o.registradaEn, o.id""", Ocurrencia.class)
                .setParameter("flujo", flujo)
                .getResultList().stream()
                .map(o -> new Hecho(o.id(), o.concepto(), o.accion(), leer(o.entrada()), leer(o.salida())))
                .toList();
    }

    private List<UUID> idsDelFlujo(UUID flujo) {
        return lectura.execute(estado -> em.createQuery("""
                        select o.id from Ocurrencia o where o.flujo = :flujo and o.estado = 'completada'
                         order by o.registradaEn, o.id""", UUID.class)
                .setParameter("flujo", flujo)
                .getResultList());
    }

    // ------------------------------------------------------------------ registro y validación

    private Concepto concepto(String nombre) {
        Concepto c = conceptos.get(nombre);
        if (c == null) {
            throw new IllegalArgumentException("Concepto desconocido: " + nombre);
        }
        return c;
    }

    private static Concepto describir(String nombre, Object implementacion) {
        Map<String, Method> acciones = new LinkedHashMap<>();
        Map<String, Method> consultas = new LinkedHashMap<>();
        for (Method m : ClassUtils.getUserClass(implementacion).getDeclaredMethods()) {
            if (!Modifier.isPublic(m.getModifiers()) || m.isSynthetic()) {
                continue;
            }
            Transactional tx = AnnotatedElementUtils.findMergedAnnotation(m, Transactional.class);
            Map<String, Method> destino = tx != null && tx.readOnly() ? consultas : acciones;
            if (destino.put(m.getName(), m) != null || (acciones.containsKey(m.getName())
                    && consultas.containsKey(m.getName()))) {
                throw new IllegalStateException(nombre + "." + m.getName() + " está sobrecargado");
            }
        }
        return new Concepto(nombre, implementacion, acciones, consultas);
    }

    /** Al arrancar: cada regla nombra conceptos, acciones, consultas, parámetros y variables que existen (ADR 0005). */
    private void validar() {
        List<String> problemas = new ArrayList<>();
        Set<String> nombres = new HashSet<>();
        for (Sincronizacion r : reglas) {
            if (!nombres.add(r.nombre)) {
                problemas.add("Regla repetida: " + r.nombre);
            }
            if (r.cuando.isEmpty() || r.entonces.isEmpty()) {
                problemas.add(r.nombre + ": necesita «cuando» y «entonces»");
            }
            Set<String> ligadas = new LinkedHashSet<>();
            for (PatronDeAccion p : r.cuando) {
                Method m = metodo(problemas, r, p.concepto, p.accion, true);
                if (m != null) {
                    revisarCampos(problemas, r, p.toString(), m, p.entrada.keySet(), false);
                }
                variables(p.entrada, ligadas);
                variables(p.salida, ligadas);
            }
            for (Object paso : r.donde) {
                if (paso instanceof PatronDeConsulta q) {
                    Method m = metodo(problemas, r, q.concepto, q.consulta, false);
                    if (m != null) {
                        revisarCampos(problemas, r, q.toString(), m, q.entrada.keySet(), true);
                    }
                    faltantes(problemas, r, q.toString(), q.entrada, ligadas);
                    variables(q.salida, ligadas);
                } else if (paso instanceof Sincronizacion.Calculo c) {
                    ligadas.add(c.variable());
                } else if (paso instanceof Sincronizacion.Ausencia a) {
                    Method m = metodo(problemas, r, a.consulta().concepto, a.consulta().consulta, false);
                    if (m != null) {
                        revisarCampos(problemas, r, a.consulta().toString(), m, a.consulta().entrada.keySet(), true);
                    }
                    faltantes(problemas, r, a.consulta().toString(), a.consulta().entrada, ligadas);
                    if (!a.consulta().salida.isEmpty()) {
                        problemas.add(r.nombre + ": sinFilas no liga variables; " + a.consulta() + " no lleva salida");
                    }
                } else if (paso instanceof Sincronizacion.Reunion u) {
                    faltantes(problemas, r, "reunir " + u.variable(), u.forma(), ligadas);
                    // Después de reunir solo quedan las variables del «cuando» y la lista.
                    Set<String> delCuando = new LinkedHashSet<>();
                    r.cuando.forEach(p -> {
                        variables(p.entrada, delCuando);
                        variables(p.salida, delCuando);
                    });
                    ligadas.retainAll(delCuando);
                    ligadas.add(u.variable());
                }
            }
            for (Invocacion inv : r.entonces) {
                Method m = metodo(problemas, r, inv.concepto, inv.accion, true);
                if (m != null) {
                    revisarCampos(problemas, r, inv.toString(), m, inv.argumentos.keySet(), true);
                }
                faltantes(problemas, r, inv.toString(), inv.argumentos, ligadas);
            }
        }
        if (!problemas.isEmpty()) {
            throw new IllegalStateException("Reglas inválidas:\n - " + String.join("\n - ", problemas));
        }
    }

    private Method metodo(List<String> problemas, Sincronizacion r, String concepto, String nombre, boolean accion) {
        Concepto c = conceptos.get(concepto);
        if (c == null) {
            problemas.add(r.nombre + ": concepto desconocido " + concepto);
            return null;
        }
        Method m = (accion ? c.acciones() : c.consultas()).get(nombre);
        if (m == null) {
            problemas.add(r.nombre + ": " + concepto + "." + nombre + " no es una " + (accion ? "acción" : "consulta"));
        }
        return m;
    }

    private static void revisarCampos(List<String> problemas, Sincronizacion r, String donde, Method m,
                                      Set<String> campos, boolean exactos) {
        Parameter[] ps = m.getParameters();
        if (ps.length == 1 && Map.class.isAssignableFrom(ps[0].getType())) {
            return;   // la acción recibe la entrada completa
        }
        Set<String> parametros = new LinkedHashSet<>();
        for (Parameter p : ps) {
            parametros.add(p.getName());
        }
        if (exactos ? !parametros.equals(campos) : !parametros.containsAll(campos)) {
            problemas.add(r.nombre + ": " + donde + " recibe " + parametros + ", la regla usa " + campos);
        }
    }

    private static void variables(Object plantilla, Set<String> destino) {
        switch (plantilla) {
            case Variable v -> destino.add(v.nombre());
            case Map<?, ?> m -> m.values().forEach(x -> variables(x, destino));
            case null, default -> { }
        }
    }

    private static void faltantes(List<String> problemas, Sincronizacion r, String donde, Object plantilla,
                                  Set<String> ligadas) {
        Set<String> usadas = new LinkedHashSet<>();
        variables(plantilla, usadas);
        usadas.removeAll(ligadas);
        if (!usadas.isEmpty()) {
            problemas.add(r.nombre + ": " + donde + " usa variables sin ligar " + usadas);
        }
    }
}
