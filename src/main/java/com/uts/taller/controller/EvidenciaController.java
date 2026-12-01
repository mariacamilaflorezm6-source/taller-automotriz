package com.uts.taller.controller;

import com.uts.taller.domain.EvidenciaFotografica;
import com.uts.taller.domain.OrdenServicio;
import com.uts.taller.domain.ReglaNegocioException;
import com.uts.taller.domain.TipoEvidencia;
import com.uts.taller.domain.Usuario;
import com.uts.taller.repository.EvidenciaFotograficaRepository;
import com.uts.taller.repository.OrdenServicioRepository;
import com.uts.taller.repository.UsuarioRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Principal;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * HU-08 y HU-12: carga de fotos con código único y galería ordenada por tipo y fecha.
 * La foto se guarda en el servidor (carpeta taller.fotos.dir); la base conserva su nombre y su código.
 */
@Controller
@RequestMapping("/evidencias")
public class EvidenciaController {

    private static final Map<String, String> EXTENSIONES = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp");

    private final OrdenServicioRepository ordenes;
    private final EvidenciaFotograficaRepository evidencias;
    private final UsuarioRepository usuarios;
    private final Path directorio;

    public EvidenciaController(OrdenServicioRepository ordenes, EvidenciaFotograficaRepository evidencias,
                               UsuarioRepository usuarios,
                               @Value("${taller.fotos.dir:./uploads}") String directorio) {
        this.ordenes = ordenes;
        this.evidencias = evidencias;
        this.usuarios = usuarios;
        this.directorio = Path.of(directorio).toAbsolutePath().normalize();
    }

    // ---------- galería ----------

    @GetMapping("/orden/{ordenId}")
    public String galeria(@PathVariable Long ordenId, Principal principal, Model model) {
        OrdenServicio orden = orden(ordenId);

        Map<TipoEvidencia, List<EvidenciaFotografica>> porTipo = new EnumMap<>(TipoEvidencia.class);
        orden.getEvidencias().stream()
                .sorted(Comparator.comparing(EvidenciaFotografica::getFechaHora))
                .forEach(e -> porTipo.computeIfAbsent(e.getTipo(), t -> new java.util.ArrayList<>()).add(e));

        Usuario usuario = usuario(principal);
        model.addAttribute("orden", orden);
        model.addAttribute("porTipo", porTipo);
        model.addAttribute("tiposPermitidos", TipoEvidencia.paraRol(usuario.getRol()));
        return "evidencias/galeria";
    }

    // ---------- carga ----------

    @PostMapping("/orden/{ordenId}")
    public String subir(@PathVariable Long ordenId, @RequestParam TipoEvidencia tipo,
                        @RequestParam(required = false) String descripcion,
                        @RequestParam("archivo") MultipartFile archivo,
                        Principal principal, RedirectAttributes ra) throws IOException {
        OrdenServicio orden = orden(ordenId);

        if (archivo == null || archivo.isEmpty()) {
            throw new ReglaNegocioException("Seleccione una foto para subir.");
        }
        String extension = EXTENSIONES.get(archivo.getContentType());
        if (extension == null) {
            throw new ReglaNegocioException("Formato no permitido: use una imagen JPG, PNG o WEBP.");
        }

        String codigo = EvidenciaFotografica.generarCodigo(evidencias.count() + 1);
        String nombreArchivo = codigo + extension;

        // La matriz de autorización (RN-03) la valida el dominio ANTES de escribir el archivo.
        orden.agregarEvidencia(codigo, tipo, nombreArchivo, descripcion, usuario(principal));

        Files.createDirectories(directorio);
        archivo.transferTo(directorio.resolve(nombreArchivo));
        ordenes.save(orden);

        ra.addFlashAttribute("ok", "Evidencia " + codigo + " (" + tipo.getEtiqueta() + ") registrada.");
        return "redirect:/evidencias/orden/" + ordenId;
    }

    // ---------- archivo de la foto ----------

    @GetMapping("/archivo/{codigo}")
    @ResponseBody
    public ResponseEntity<Resource> archivo(@PathVariable String codigo) {
        EvidenciaFotografica evidencia = evidencias.findByCodigo(codigo)
                .orElseThrow(() -> new ReglaNegocioException("Evidencia no encontrada."));
        Path ruta = directorio.resolve(evidencia.getRutaArchivo()).normalize();
        if (!ruta.startsWith(directorio) || !Files.isReadable(ruta)) {
            return ResponseEntity.notFound().build();
        }
        String nombre = ruta.getFileName().toString();
        MediaType tipo = nombre.endsWith(".png") ? MediaType.IMAGE_PNG
                : nombre.endsWith(".webp") ? MediaType.parseMediaType("image/webp")
                : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(tipo).body(new PathResource(ruta));
    }

    private OrdenServicio orden(Long id) {
        return ordenes.findById(id).orElseThrow(() -> new ReglaNegocioException("Orden no encontrada."));
    }

    private Usuario usuario(Principal principal) {
        return usuarios.findByUsername(principal.getName())
                .orElseThrow(() -> new ReglaNegocioException("Usuario no encontrado."));
    }
}
