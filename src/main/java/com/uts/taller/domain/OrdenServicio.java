package com.uts.taller.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "ordenes_servicio")
public class OrdenServicio {

    /** IVA del 19 % (RN-02). */
    private static final BigDecimal TASA_IVA = new BigDecimal("0.19");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String codigo;

    @Column(nullable = false, length = 120)
    private String titulo;

    @Column(length = 1000)
    private String descripcion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoServicio tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoOrden estado = EstadoOrden.ABIERTA;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehiculo_id")
    private Vehiculo vehiculo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asesor_id")
    private Usuario asesor;

    /** Mecánico que tomó la orden al iniciar el diagnóstico. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mecanico_id")
    private Usuario mecanico;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bahia_id")
    private BahiaTaller bahia;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cerrada_por_id")
    private Usuario cerradaPor;

    @Column(length = 2000)
    private String diagnostico;

    // ---- presupuesto (RN-02): BigDecimal, precisión 14, escala 2 ----

    @Column(nullable = false, precision = 14, scale = 2, columnDefinition = "numeric(14,2) default 0")
    private BigDecimal subtotal = BigDecimal.ZERO.setScale(2);

    @Column(nullable = false, precision = 14, scale = 2, columnDefinition = "numeric(14,2) default 0")
    private BigDecimal iva = BigDecimal.ZERO.setScale(2);

    @Column(nullable = false, precision = 14, scale = 2, columnDefinition = "numeric(14,2) default 0")
    private BigDecimal total = BigDecimal.ZERO.setScale(2);

    /** Jefe de taller que aprobó el diagnóstico y el presupuesto (RN-03 / RN-05). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "aprobado_por_id")
    private Usuario aprobadoPor;

    private LocalDateTime fechaAprobacion;

    // ---- entrega en patio (HU-20) ----

    @Column(length = 120)
    private String entregadoA;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "entrega_registrada_por_id")
    private Usuario entregaRegistradaPor;

    private LocalDateTime fechaEntrega;

    // ---- colecciones: se propaga el guardado, NUNCA el borrado ----

    @OneToMany(mappedBy = "orden", cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    private List<EvidenciaFotografica> evidencias = new ArrayList<>();

    @OneToMany(mappedBy = "orden", cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    private List<TrasladoBahia> traslados = new ArrayList<>();

    @OneToMany(mappedBy = "orden", cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    private List<DetalleReparacion> detalles = new ArrayList<>();

    @OneToMany(mappedBy = "orden", cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    @OrderBy("fechaHora ASC, id ASC")
    private List<EventoOrden> eventos = new ArrayList<>();

    @OneToOne(mappedBy = "orden", cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    private ActaEntrega acta;

    @Column(nullable = false)
    private LocalDateTime fechaIngreso;

    private LocalDateTime fechaCierre;

    protected OrdenServicio() {
        // requerido por JPA
    }

    /** Solo se crea desde {@link Vehiculo#abrirOrden}, que garantiza una sola orden abierta por vehículo. */
    OrdenServicio(String codigo, String titulo, String descripcion, TipoServicio tipo,
                  Vehiculo vehiculo, Usuario asesor) {
        if (codigo == null || codigo.isBlank()) {
            throw new ReglaNegocioException("La orden requiere un código.");
        }
        if (titulo == null || titulo.isBlank()) {
            throw new ReglaNegocioException("La orden requiere un título.");
        }
        if (tipo == null) {
            throw new ReglaNegocioException("Debe indicar el tipo de servicio.");
        }
        if (asesor == null || !asesor.tieneRol(Rol.ASESOR_SERVICIO) || !asesor.isActivo()) {
            throw new ReglaNegocioException("Solo un asesor de servicio activo puede registrar una orden de ingreso.");
        }
        this.codigo = codigo;
        this.titulo = titulo.trim();
        this.descripcion = (descripcion == null || descripcion.isBlank()) ? null : descripcion.trim();
        this.tipo = tipo;
        this.vehiculo = vehiculo;
        this.asesor = asesor;
        this.estado = EstadoOrden.ABIERTA;
        this.fechaIngreso = LocalDateTime.now();
        registrar("Orden registrada (" + tipo.getEtiqueta() + ")", asesor);
    }

    /** Código legible: OS-2026-0001. */
    public static String generarCodigo(long consecutivo) {
        return String.format("OS-%d-%04d", Year.now().getValue(), consecutivo);
    }

    // =====================================================================
    // RN-01: ciclo de vida
    // =====================================================================

    /** Transición pura ABIERTA → EN_DIAGNOSTICO. En la operación se usa la variante con mecánico. */
    public void iniciarDiagnostico() {
        avanzarA(EstadoOrden.EN_DIAGNOSTICO, null);
    }

    /**
     * HU-11: el mecánico toma la orden e inicia el diagnóstico. Exige que el vehículo ya esté
     * ubicado en una bahía (flujo asesor → patio → mecánico).
     */
    public void iniciarDiagnostico(Usuario mecanico) {
        exigirRol(mecanico, "Solo un mecánico activo puede iniciar el diagnóstico.", Rol.MECANICO);
        if (estado == EstadoOrden.ABIERTA && bahia == null) {
            throw new ReglaNegocioException("El vehículo aún no tiene bahía: el encargado de patio debe asignarla "
                    + "antes de iniciar el diagnóstico.");
        }
        avanzarA(EstadoOrden.EN_DIAGNOSTICO, mecanico);
        this.mecanico = mecanico;
    }

    /** HU-11: registra (o actualiza) el diagnóstico mientras la orden está EN_DIAGNOSTICO. */
    public void registrarDiagnostico(String texto, Usuario mecanico) {
        exigirRol(mecanico, "Solo un mecánico activo puede registrar el diagnóstico.", Rol.MECANICO);
        if (estado != EstadoOrden.EN_DIAGNOSTICO) {
            throw new ReglaNegocioException("El diagnóstico solo se registra mientras la orden está En diagnóstico.");
        }
        exigirMecanicoDeLaOrden(mecanico, "El diagnóstico lo registra el mecánico que tomó la orden.");
        if (texto == null || texto.isBlank()) {
            throw new ReglaNegocioException("El diagnóstico no puede estar vacío.");
        }
        this.diagnostico = texto.trim();
        registrar("Diagnóstico registrado", mecanico);
    }

    /** RN-04 · HU-13: no se pasa a EN_REPARACION sin al menos una evidencia de tipo INGRESO. */
    public void iniciarReparacion() {
        if (estado == EstadoOrden.EN_DIAGNOSTICO && !tieneEvidenciaDeIngreso()) {
            throw new ReglaNegocioException("La orden " + codigo + " no puede pasar a En reparación: "
                    + "falta al menos una foto de INGRESO.");
        }
        avanzarA(EstadoOrden.EN_REPARACION, mecanico);
    }

    /** Transición pura EN_REPARACION → LISTA_ENTREGA. En la operación se usa la variante con mecánico. */
    public void marcarListaEntrega() {
        avanzarA(EstadoOrden.LISTA_ENTREGA, null);
    }

    /** HU-15: el mecánico de la orden la marca lista para entrega; exige tener presupuesto. */
    public void marcarListaEntrega(Usuario mecanico) {
        exigirRol(mecanico, "Solo un mecánico activo puede marcar la orden como lista para entrega.", Rol.MECANICO);
        exigirMecanicoDeLaOrden(mecanico, "La orden la marca lista el mecánico que la tomó.");
        if (estado == EstadoOrden.EN_REPARACION && !tienePresupuesto()) {
            throw new ReglaNegocioException("Registre el presupuesto antes de marcar la orden como lista para entrega.");
        }
        avanzarA(EstadoOrden.LISTA_ENTREGA, mecanico);
    }

    /**
     * RN-05: la orden debe estar en LISTA_ENTREGA y el jefe de taller debe haber aprobado el trabajo.
     * Quien repara no cierra (segregación de funciones). La orden queda de solo lectura y la bahía
     * se libera. Es idempotente: si ya está CERRADA no cambia nada y no vuelve a liberar la bahía.
     */
    public void cerrar(Usuario usuario) {
        if (estado == EstadoOrden.CERRADA) {
            return;
        }
        if (usuario == null) {
            throw new ReglaNegocioException("Debe indicarse quién cierra la orden.");
        }
        if (mecanico != null && mecanico.getUsername().equals(usuario.getUsername())) {
            throw new ReglaNegocioException("Quien repara no cierra la orden (segregación de funciones).");
        }
        if (!usuario.isActivo() || !usuario.tieneRol(Rol.JEFE_TALLER)) {
            throw new ReglaNegocioException("Solo el jefe de taller puede autorizar el cierre de la orden.");
        }
        if (estado != EstadoOrden.LISTA_ENTREGA) {
            throw errorDeCiclo(EstadoOrden.CERRADA);
        }
        if (aprobadoPor == null) {
            throw new ReglaNegocioException("El jefe de taller debe aprobar el trabajo antes de cerrar la orden.");
        }
        avanzarA(EstadoOrden.CERRADA, usuario);
        this.cerradaPor = usuario;
        this.fechaCierre = LocalDateTime.now();
        if (bahia != null) {
            bahia.liberarSiAtiende(this);
        }
    }

    /**
     * HU-19: cierra la orden y genera el acta de entrega (quién autorizó, quién recibe y cuándo).
     * Exige que el encargado de patio haya registrado la entrega. Idempotente: si la orden ya está
     * cerrada con acta, devuelve la misma acta sin duplicarla.
     */
    public ActaEntrega cerrarConActa(Usuario jefe, String observaciones) {
        if (estado == EstadoOrden.CERRADA) {
            if (acta != null) {
                return acta;
            }
            throw new ReglaNegocioException("La orden ya está cerrada sin acta de entrega.");
        }
        if (entregadoA == null) {
            throw new ReglaNegocioException("El encargado de patio debe registrar la entrega (quién recibe el "
                    + "vehículo) antes de cerrar la orden.");
        }
        cerrar(jefe);
        return ActaEntrega.generar(this, jefe, entregadoA, observaciones);
    }

    /** Solo se avanza un paso a la vez y no hay retrocesos. */
    private void avanzarA(EstadoOrden siguiente, Usuario usuario) {
        if (siguiente.anterior() != estado) {
            throw errorDeCiclo(siguiente);
        }
        this.estado = siguiente;
        registrar("Estado: " + siguiente.getEtiqueta(), usuario);
    }

    private ReglaNegocioException errorDeCiclo(EstadoOrden destino) {
        return new ReglaNegocioException("La orden " + codigo + " no puede pasar de "
                + estado.getEtiqueta() + " a " + destino.getEtiqueta()
                + ": el ciclo avanza un paso a la vez y no admite retrocesos.");
    }

    // =====================================================================
    // Bahías: asignación y traslados (RN-01, RN-04)
    // =====================================================================

    /** RN-01: la bahía pasa a OCUPADA; si estaba ocupada o en mantenimiento se lanza ReglaNegocioException. */
    public void asignarBahia(BahiaTaller nueva) {
        asignarBahiaInterno(nueva, null);
    }

    /** HU-09: solo el encargado de patio asigna bahías. */
    public void asignarBahia(BahiaTaller nueva, Usuario usuario) {
        exigirRol(usuario, "Solo el encargado de patio puede asignar bahías.", Rol.ENCARGADO_PATIO);
        asignarBahiaInterno(nueva, usuario);
    }

    private void asignarBahiaInterno(BahiaTaller nueva, Usuario usuario) {
        if (estado == EstadoOrden.CERRADA) {
            throw new ReglaNegocioException("No se puede asignar una bahía a una orden cerrada.");
        }
        if (nueva == null) {
            throw new ReglaNegocioException("Debe indicar la bahía.");
        }
        if (this.bahia != null) {
            throw new ReglaNegocioException("La orden " + codigo + " ya tiene la bahía " + bahia.getCodigo()
                    + " asignada; use un traslado para moverla.");
        }
        nueva.ocupar(this);
        this.bahia = nueva;
        registrar("Bahía " + nueva.getCodigo() + " asignada", usuario);
    }

    /**
     * HU-10 · RN-04: mueve el vehículo a otra bahía y deja registrado origen, destino, usuario,
     * fecha y hora. La bahía de origen queda DISPONIBLE y la de destino OCUPADA.
     */
    public TrasladoBahia trasladarA(BahiaTaller destino, Usuario usuario) {
        exigirRol(usuario, "Solo el encargado de patio puede registrar traslados.", Rol.ENCARGADO_PATIO);
        if (estado == EstadoOrden.CERRADA) {
            throw new ReglaNegocioException("No se puede trasladar el vehículo de una orden cerrada.");
        }
        if (bahia == null) {
            throw new ReglaNegocioException("La orden " + codigo + " aún no tiene bahía: asígnela antes de trasladar.");
        }
        if (destino == null) {
            throw new ReglaNegocioException("Debe indicar la bahía de destino.");
        }
        if (destino == bahia) {
            throw new ReglaNegocioException("La bahía de destino es la misma donde ya está el vehículo.");
        }
        BahiaTaller origen = this.bahia;
        destino.ocupar(this);            // lanza ReglaNegocioException si está ocupada o en mantenimiento
        origen.liberarSiAtiende(this);
        this.bahia = destino;

        TrasladoBahia traslado = new TrasladoBahia(this, origen, destino, usuario);
        traslados.add(traslado);
        registrar("Traslado " + origen.getCodigo() + " → " + destino.getCodigo(), usuario);
        return traslado;
    }

    // =====================================================================
    // RN-03: evidencias inmutables y matriz de autorización
    // =====================================================================

    /**
     * HU-08 y HU-12: registra una evidencia. Matriz: INGRESO → asesor; DIAGNOSTICO/REPARACION → mecánico;
     * ENTREGA → encargado de patio. Una evidencia guardada no se modifica ni se elimina.
     */
    public EvidenciaFotografica agregarEvidencia(String codigoEvidencia, TipoEvidencia tipoEvidencia,
                                                 String rutaArchivo, String descripcionEvidencia, Usuario usuario) {
        if (usuario == null || !usuario.isActivo()) {
            throw new ReglaNegocioException("Debe indicarse un usuario activo que registra la evidencia.");
        }
        if (tipoEvidencia == null) {
            throw new ReglaNegocioException("Debe indicar el tipo de evidencia.");
        }
        if (!tipoEvidencia.permiteA(usuario.getRol())) {
            throw new ReglaNegocioException("El rol " + usuario.getRol().getEtiqueta()
                    + " no puede registrar evidencias de tipo " + tipoEvidencia.getEtiqueta()
                    + " (solo " + tipoEvidencia.getRolPermitido().getEtiqueta() + ").");
        }
        if (estado == EstadoOrden.CERRADA) {
            throw new ReglaNegocioException("La orden está cerrada: es de solo lectura.");
        }
        if (codigoEvidencia == null || codigoEvidencia.isBlank() || rutaArchivo == null || rutaArchivo.isBlank()) {
            throw new ReglaNegocioException("La evidencia requiere código y archivo.");
        }
        boolean repetido = evidencias.stream().anyMatch(e -> e.getCodigo().equals(codigoEvidencia));
        if (repetido) {
            throw new ReglaNegocioException("Ya existe una evidencia con el código " + codigoEvidencia + ".");
        }
        EvidenciaFotografica nueva = new EvidenciaFotografica(codigoEvidencia, tipoEvidencia, rutaArchivo,
                descripcionEvidencia, this, usuario);
        evidencias.add(nueva);
        registrar("Evidencia " + codigoEvidencia + " (" + tipoEvidencia.getEtiqueta() + ")", usuario);
        return nueva;
    }

    public boolean tieneEvidenciaDeIngreso() {
        return evidencias.stream().anyMatch(EvidenciaFotografica::esDeIngreso);
    }

    public boolean tieneEvidenciaDeEntrega() {
        return evidencias.stream().anyMatch(e -> e.getTipo() == TipoEvidencia.ENTREGA);
    }

    // =====================================================================
    // RN-02: presupuesto atómico y cálculo de costos
    // =====================================================================

    /**
     * HU-15: agrega un conjunto de líneas al presupuesto. ATÓMICO: si una línea es inválida
     * (cantidad cero, precio negativo...) no se guarda ninguna. Recalcula subtotal, IVA y total.
     */
    public void agregarDetalles(List<LineaPresupuesto> lineas, Usuario mecanico) {
        exigirNoCerrada("El presupuesto de una orden cerrada no se puede modificar.");
        exigirRol(mecanico, "Solo un mecánico activo puede registrar el presupuesto.", Rol.MECANICO);
        exigirMecanicoDeLaOrden(mecanico, "El presupuesto lo registra el mecánico que tomó la orden.");
        if (estado != EstadoOrden.EN_DIAGNOSTICO && estado != EstadoOrden.EN_REPARACION) {
            throw new ReglaNegocioException("El presupuesto se registra mientras la orden está En diagnóstico o En reparación.");
        }
        if (aprobadoPor != null) {
            throw new ReglaNegocioException("El presupuesto ya fue aprobado: solo el jefe de taller puede anular líneas.");
        }
        if (lineas == null || lineas.isEmpty()) {
            throw new ReglaNegocioException("Agregue al menos una línea al presupuesto.");
        }
        // Primero se valida TODO (se crean en una lista temporal); solo si todas son válidas se agregan.
        List<DetalleReparacion> nuevas = new ArrayList<>();
        int numero = 1;
        for (LineaPresupuesto linea : lineas) {
            nuevas.add(new DetalleReparacion(this, linea, numero++));
        }
        detalles.addAll(nuevas);
        calcularPresupuesto();
        registrar("Presupuesto: " + nuevas.size() + " línea(s) agregada(s); total " + total, mecanico);
    }

    /**
     * Subtotal = Σ(horas × tarifa) + Σ(cantidad × precio unitario) de las líneas NO anuladas.
     * IVA = Subtotal × 0,19 (HALF_UP, 2 decimales). Total = Subtotal + IVA.
     */
    public void calcularPresupuesto() {
        BigDecimal suma = BigDecimal.ZERO;
        for (DetalleReparacion d : detalles) {
            if (!d.isAnulado()) {
                suma = suma.add(d.importe());
            }
        }
        this.subtotal = suma.setScale(2, RoundingMode.HALF_UP);
        this.iva = subtotal.multiply(TASA_IVA).setScale(2, RoundingMode.HALF_UP);
        this.total = subtotal.add(iva).setScale(2, RoundingMode.HALF_UP);
    }

    public boolean tienePresupuesto() {
        return detalles.stream().anyMatch(d -> !d.isAnulado());
    }

    /**
     * HU-16 · RN-03: el jefe de taller aprueba el diagnóstico y el presupuesto. Exige diagnóstico
     * registrado y al menos una línea vigente. Idempotente.
     */
    public void aprobar(Usuario jefe) {
        exigirNoCerrada("La orden está cerrada: es de solo lectura.");
        exigirRol(jefe, "Solo el jefe de taller puede aprobar el diagnóstico y el presupuesto.", Rol.JEFE_TALLER);
        if (aprobadoPor != null) {
            return;
        }
        if (estado != EstadoOrden.EN_REPARACION && estado != EstadoOrden.LISTA_ENTREGA) {
            throw new ReglaNegocioException("La aprobación se da cuando la orden está En reparación o Lista para entrega.");
        }
        if (diagnostico == null) {
            throw new ReglaNegocioException("No se puede aprobar: la orden no tiene diagnóstico.");
        }
        if (!tienePresupuesto()) {
            throw new ReglaNegocioException("No se puede aprobar: la orden no tiene presupuesto.");
        }
        this.aprobadoPor = jefe;
        this.fechaAprobacion = LocalDateTime.now();
        detalles.forEach(d -> d.aprobar(jefe));
        registrar("Diagnóstico y presupuesto aprobados (total " + total + ")", jefe);
    }

    /**
     * HU-18 · RN-03: anula una línea del presupuesto. Solo JEFE_TALLER o ADMIN, con motivo; queda
     * autorizadoPor. Recalcula el presupuesto y exige una nueva aprobación.
     */
    public void anularDetalle(DetalleReparacion detalle, Usuario usuario, String motivo) {
        exigirNoCerrada("El presupuesto de una orden cerrada no se puede modificar.");
        if (detalle == null || !detalles.contains(detalle)) {
            throw new ReglaNegocioException("La línea no pertenece a esta orden.");
        }
        detalle.anular(usuario, motivo);   // valida rol y motivo
        calcularPresupuesto();
        if (aprobadoPor != null) {
            this.aprobadoPor = null;       // el presupuesto cambió: requiere nueva aprobación
            this.fechaAprobacion = null;
        }
        registrar("Línea anulada: " + detalle.getDescripcion() + " — motivo: " + motivo.trim(), usuario);
    }

    // =====================================================================
    // HU-20: entrega en patio
    // =====================================================================

    /**
     * El encargado de patio registra a quién se entrega el vehículo. Exige: orden LISTA_ENTREGA,
     * trabajo aprobado por el jefe (ningún vehículo se entrega sin aprobación) y foto de ENTREGA.
     */
    public void registrarEntrega(String recibidoPor, Usuario usuario) {
        exigirRol(usuario, "Solo el encargado de patio puede registrar la entrega del vehículo.", Rol.ENCARGADO_PATIO);
        if (estado != EstadoOrden.LISTA_ENTREGA) {
            throw new ReglaNegocioException("La entrega se registra cuando la orden está Lista para entrega.");
        }
        if (aprobadoPor == null) {
            throw new ReglaNegocioException("El vehículo no se puede entregar sin la aprobación del jefe de taller.");
        }
        if (!tieneEvidenciaDeEntrega()) {
            throw new ReglaNegocioException("Suba primero la foto de ENTREGA del vehículo.");
        }
        if (recibidoPor == null || recibidoPor.isBlank()) {
            throw new ReglaNegocioException("Indique quién recibe el vehículo.");
        }
        if (entregadoA != null) {
            throw new ReglaNegocioException("La entrega de esta orden ya fue registrada.");
        }
        this.entregadoA = recibidoPor.trim();
        this.entregaRegistradaPor = usuario;
        this.fechaEntrega = LocalDateTime.now();
        registrar("Entrega registrada: recibe " + entregadoA, usuario);
    }

    // =====================================================================

    void vincularActa(ActaEntrega nueva) {
        if (this.acta != null) {
            throw new ReglaNegocioException("La orden " + codigo + " ya tiene acta de entrega: solo puede haber una.");
        }
        this.acta = nueva;
        registrar("Acta de entrega generada: recibe " + nueva.getEntregadaA(), nueva.getAutorizadaPor());
    }

    private void registrar(String accion, Usuario usuario) {
        eventos.add(new EventoOrden(this, accion, usuario));
    }

    private void exigirNoCerrada(String mensaje) {
        if (estado == EstadoOrden.CERRADA) {
            throw new ReglaNegocioException(mensaje);
        }
    }

    private void exigirMecanicoDeLaOrden(Usuario usuario, String mensaje) {
        if (this.mecanico == null || !this.mecanico.getUsername().equals(usuario.getUsername())) {
            throw new ReglaNegocioException(mensaje);
        }
    }

    private static void exigirRol(Usuario usuario, String mensaje, Rol... roles) {
        if (usuario == null || !usuario.isActivo() || !usuario.tieneRol(roles)) {
            throw new ReglaNegocioException(mensaje);
        }
    }

    public boolean estaAbierta() {
        return estado != EstadoOrden.CERRADA;
    }

    public boolean estaAprobada() {
        return aprobadoPor != null;
    }

    public boolean tieneEntregaRegistrada() {
        return entregadoA != null;
    }

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public String getTitulo() { return titulo; }
    public String getDescripcion() { return descripcion; }
    public TipoServicio getTipo() { return tipo; }
    public EstadoOrden getEstado() { return estado; }
    public Vehiculo getVehiculo() { return vehiculo; }
    public Usuario getAsesor() { return asesor; }
    public Usuario getMecanico() { return mecanico; }
    public BahiaTaller getBahia() { return bahia; }
    public Usuario getCerradaPor() { return cerradaPor; }
    public String getDiagnostico() { return diagnostico; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getIva() { return iva; }
    public BigDecimal getTotal() { return total; }
    public Usuario getAprobadoPor() { return aprobadoPor; }
    public LocalDateTime getFechaAprobacion() { return fechaAprobacion; }
    public String getEntregadoA() { return entregadoA; }
    public Usuario getEntregaRegistradaPor() { return entregaRegistradaPor; }
    public LocalDateTime getFechaEntrega() { return fechaEntrega; }
    public ActaEntrega getActa() { return acta; }
    public LocalDateTime getFechaIngreso() { return fechaIngreso; }
    public LocalDateTime getFechaCierre() { return fechaCierre; }
    public List<EvidenciaFotografica> getEvidencias() { return Collections.unmodifiableList(evidencias); }
    public List<TrasladoBahia> getTraslados() { return Collections.unmodifiableList(traslados); }
    public List<DetalleReparacion> getDetalles() { return Collections.unmodifiableList(detalles); }
    public List<EventoOrden> getEventos() { return Collections.unmodifiableList(eventos); }
}
