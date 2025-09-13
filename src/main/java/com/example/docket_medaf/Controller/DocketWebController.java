package com.example.docket_medaf.Controller;

import com.example.docket_medaf.Dto.DocketCreateRequest;
import com.example.docket_medaf.Dto.DocketDto;
import com.example.docket_medaf.Dto.DocketUpdateRequest;
import com.example.docket_medaf.Entity.Docket;
import com.example.docket_medaf.Service.DocketService;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/dockets")
@RequiredArgsConstructor
@Slf4j
public class DocketWebController {

    private final DocketService docketService;

    /*
     * ===========================
     * LISTE + RECHERCHE + PAGER
     * ===========================
     */
    @GetMapping
    public String index(@RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort,
            Model model) {

        try {
            Sort.Direction direction = sort.toLowerCase().contains("desc") ? Sort.Direction.DESC : Sort.Direction.ASC;
            String property = sort.split(",")[0];
            PageRequest pageRequest = PageRequest.of(page, size, Sort.by(direction, property));

            Page<Docket> docketsPage = docketService.listForPage(q, pageRequest);

            model.addAttribute("page", docketsPage);
            model.addAttribute("param", q);
            model.addAttribute("sort", sort);
            model.addAttribute("pageTitle", "Tableau des Dossiers");

            // view = templates/dockets/list.html
            return "dockets/list";

        } catch (Exception e) {
            log.error("Erreur lors du chargement de la liste des dockets", e);
            model.addAttribute("error", "Erreur lors du chargement des données");
            return "error";
        }
    }

    /*
     * ===========================
     * DÉTAIL D’UN DOCKET
     * ===========================
     */
    @GetMapping("/{id}")
    public String show(@PathVariable Long id, Model model) {
        try {
            DocketDto docket = docketService.get(id);
            List<?> statusHistory = docketService.findStatusByDocket(id);
            List<?> ltaDocuments = docketService.findDocsByDocketAndType(id, "LTA");
            List<?> podDocuments = docketService.findDocsByDocketAndType(id, "POD");

            model.addAttribute("docket", docket);
            model.addAttribute("statuses", statusHistory);
            model.addAttribute("documentsLTA", ltaDocuments);
            model.addAttribute("documentsPOD", podDocuments);
            model.addAttribute("pageTitle", "Dossier " + docket.getDocketNumber());

            // view = templates/dockets/detail.html
            return "dockets/detail";

        } catch (Exception e) {
            log.error("Docket {} introuvable", id, e);
            model.addAttribute("error", "Docket non trouvé");
            return "error";
        }
    }

    /*
     * ===========================
     * JSON POUR REMPLIR MODAL
     * ===========================
     */
    @GetMapping("/api/{id}")
    @ResponseBody
    public ResponseEntity<DocketDto> api(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(docketService.get(id));
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }

    /*
     * ===========================
     * CRÉATION
     * ===========================
     */
    @PostMapping
    public String create(@ModelAttribute DocketCreateRequest request, Model model) {
        try {
            // valeurs par défaut
            if (!StringUtils.hasText(request.getStatus()))
                request.setStatus("Shipped");
            // if (request.getCreatedAt() == null)
            // request.setCreatedAt(LocalDateTime.now());

            DocketDto created = docketService.create(request);
            return "redirect:/dockets/" + created.getId();

        } catch (Exception e) {
            log.error("Erreur lors de la création du docket", e);
            model.addAttribute("error", "Erreur lors de la création");
            model.addAttribute("docket", request);
            return "dockets/new"; // si عندك صفحة new.html، وإلا رجّع لائحة
        }
    }

    /*
     * ===========================
     * MISE À JOUR
     * ===========================
     */
    @PostMapping("/{id}")
    public String update(@PathVariable Long id,
            @ModelAttribute DocketUpdateRequest request,
            Model model) {
        try {
            docketService.update(id, request);
            return "redirect:/dockets/" + id;

        } catch (Exception e) {
            log.error("Erreur lors de la mise à jour du docket {}", id, e);
            model.addAttribute("error", "Erreur lors de la mise à jour");
            model.addAttribute("docket", request);
            return "dockets/edit";
        }
    }

    /*
     * ===========================
     * SUPPRESSION
     * ===========================
     */
    @GetMapping("/{id}/delete") // GET لاستدعاء سريع من زرّ DELETE
    public String delete(@PathVariable Long id) {
        try {
            docketService.delete(id);
            return "redirect:/dockets";
        } catch (Exception e) {
            log.error("Erreur lors de la suppression du docket {}", id, e);
            return "redirect:/dockets?error=delete";
        }
    }

    /*
     * ===========================
     * EXPORT CSV
     * ===========================
     */
    @GetMapping("/export")
    public void exportCsv(@RequestParam(defaultValue = "") String q, HttpServletResponse response) {
        try {
            List<DocketDto> dockets = docketService.export(q);

            response.setContentType("text/csv; charset=UTF-8");
            response.setHeader("Content-Disposition", "attachment; filename=\"dockets_export.csv\"");

            response.getWriter().write("ID,Docket Number,Sender,Receiver,Status\n");
            for (DocketDto d : dockets) {
                response.getWriter().write(String.format(
                        "%d,%s,%s,%s,%s%n",
                        d.getId(), d.getDocketNumber(), d.getSender(), d.getReceiver(), d.getStatus()));
            }
        } catch (IOException e) {
            log.error("Erreur lors de l'export CSV", e);
        }
    }

    /*
     * ===========================
     * UPLOAD CSV
     * ===========================
     */
    @PostMapping("/upload-csv")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> uploadCsv(@RequestParam("file") MultipartFile file) {
        Map<String, Object> resp = new HashMap<>();
        try {
            if (file.isEmpty()) {
                resp.put("success", false);
                resp.put("message", "Fichier vide");
                return ResponseEntity.badRequest().body(resp);
            }
            // TODO: parser et importer
            resp.put("success", true);
            resp.put("message", "Fichier CSV traité avec succès");
            resp.put("imported", 0);
            return ResponseEntity.ok(resp);

        } catch (Exception e) {
            log.error("Erreur lors de l'upload CSV", e);
            resp.put("success", false);
            resp.put("message", "Erreur lors du traitement du fichier");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(resp);
        }
    }

    /*
     * ===========================
     * UPLOAD DOCUMENT (LTA/POD)
     * ===========================
     */
    @PostMapping("/{id}/documents")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> uploadDocument(@PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @RequestParam("type") String type) {
        Map<String, Object> resp = new HashMap<>();
        try {
            if (file.isEmpty()) {
                resp.put("success", false);
                resp.put("message", "Fichier vide");
                return ResponseEntity.badRequest().body(resp);
            }
            // TODO: sauvegarder le document via service
            resp.put("success", true);
            resp.put("message", "Document " + type + " uploadé avec succès");
            resp.put("filename", file.getOriginalFilename());
            resp.put("type", type);
            return ResponseEntity.ok(resp);

        } catch (Exception e) {
            log.error("Erreur upload document pour docket {}", id, e);
            resp.put("success", false);
            resp.put("message", "Erreur lors de l'upload du document");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(resp);
        }
    }

    /*
     * ===========================
     * HISTORIQUE DES STATUTS (JSON)
     * ===========================
     */
    @GetMapping("/{id}/status-history")
    @ResponseBody
    public ResponseEntity<List<?>> getStatusHistory(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(docketService.findStatusByDocket(id));
        } catch (Exception e) {
            log.error("Erreur historique statuts pour docket {}", id, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
