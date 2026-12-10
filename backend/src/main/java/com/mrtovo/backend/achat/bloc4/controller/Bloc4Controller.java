package com.mrtovo.backend.achat.bloc4.controller;
import com.mrtovo.backend.achat.bloc4.dto.Bloc4Requests.*; import com.mrtovo.backend.achat.bloc4.service.Bloc4Service; import jakarta.validation.Valid; import org.springframework.security.access.prepost.PreAuthorize; import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*; import java.util.List; import java.util.Map;
@RestController @RequestMapping("/api/bloc4")
public class Bloc4Controller {
 private final Bloc4Service service; public Bloc4Controller(Bloc4Service service){this.service=service;}
 @GetMapping("/bons-commande") @PreAuthorize("hasAnyRole('RH','FINANCE','DIRECTION')") public List<Map<String,Object>> lister(){return service.lister();}
 @GetMapping("/bons-commande/{id}") @PreAuthorize("hasAnyRole('RH','FINANCE','DIRECTION')") public Map<String,Object> detail(@PathVariable Long id){return service.detail(id);}
 @PostMapping("/bons-commande") @PreAuthorize("hasRole('RH')") public Map<String,Object> creer(@Valid @RequestBody ProformaValide p,Authentication a){return service.creer(p,a.getName());}
 @PostMapping("/bons-commande/{id}/budget") @PreAuthorize("hasRole('FINANCE')") public Map<String,Object> budget(@PathVariable Long id,@Valid @RequestBody Budget b,Authentication a){return service.budget(id,b,a.getName());}
 @PostMapping("/bons-commande/{id}/approuver") @PreAuthorize("hasRole('DIRECTION')") public Map<String,Object> approuver(@PathVariable Long id,Authentication a){return service.approuver(id,a.getName());}
 @PostMapping("/bons-commande/{id}/annuler") @PreAuthorize("hasRole('RH')") public Map<String,Object> annuler(@PathVariable Long id){return service.annuler(id);}
 @PostMapping("/bons-commande/{id}/cloturer") @PreAuthorize("hasAnyRole('RH','FINANCE')") public Map<String,Object> cloturer(@PathVariable Long id){return service.cloturer(id);}
 @PostMapping("/bons-commande/{id}/receptions") @PreAuthorize("hasRole('RH')") public Map<String,Object> reception(@PathVariable Long id,@Valid @RequestBody Reception r){return service.creerReception(id,r);}
 @PostMapping("/receptions/{brId}/lignes/{ligneId}/decision-surplus") @PreAuthorize("hasRole('DIRECTION')") public Map<String,Object> surplus(@PathVariable Long brId,@PathVariable Long ligneId,@Valid @RequestBody DecisionSurplus d,Authentication a){return service.decider(brId,ligneId,d,a.getName());}
 @PostMapping("/receptions/{id}/valider") @PreAuthorize("hasRole('RH')") public Map<String,Object> valider(@PathVariable Long id){return service.valider(id);}
 @GetMapping("/evenements-integration") @PreAuthorize("hasAnyRole('RH','FINANCE','DIRECTION')") public List<Map<String,Object>> events(){return service.evenements();}
 @PostMapping("/evenements-integration/{id}/acquitter") @PreAuthorize("hasRole('RH')") public void acquitter(@PathVariable Long id){service.acquitterEvenement(id);}
}
