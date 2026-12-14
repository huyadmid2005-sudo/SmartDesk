package com.smartdesk.ticket;
import com.smartdesk.common.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.nio.charset.StandardCharsets;
import java.util.*;
@RestController
@RequestMapping("/api/v1/tickets/{id}")
public class CommunicationController {
    private final CommunicationService service;
    public CommunicationController(CommunicationService service){this.service=service;}
    private <T> ApiResponse<T> ok(T data){return ApiResponse.success("SUCCESS","Thành công.",data);}
    @GetMapping("/comments") @PreAuthorize("hasAnyAuthority('TICKET_VIEW_OWN','TICKET_VIEW_DEPARTMENT')")
    public ApiResponse<List<Map<String,Object>>> comments(Authentication a,@PathVariable long id){return ok(service.comments(a,id));}
    @PostMapping("/comments") @PreAuthorize("hasAnyAuthority('TICKET_COMMENT','TICKET_INTERNAL_NOTE')")
    public ResponseEntity<ApiResponse<Map<String,Object>>> comment(Authentication a,@PathVariable long id,@Valid @RequestBody CommunicationService.Comment r){return ResponseEntity.status(201).body(ok(service.comment(a,id,r)));}
    @GetMapping("/attachments") @PreAuthorize("hasAnyAuthority('TICKET_VIEW_OWN','TICKET_VIEW_DEPARTMENT')")
    public ApiResponse<List<Map<String,Object>>> files(Authentication a,@PathVariable long id){return ok(service.files(a,id));}
    @PostMapping(value="/attachments",consumes=MediaType.MULTIPART_FORM_DATA_VALUE) @PreAuthorize("hasAuthority('TICKET_COMMENT')")
    public ResponseEntity<ApiResponse<Map<String,Object>>> upload(Authentication a,@PathVariable long id,@RequestParam MultipartFile file,@RequestParam(required=false) Long commentId,@RequestParam(required=false) Long resolutionId){return ResponseEntity.status(201).body(ok(service.upload(a,id,file,commentId,resolutionId)));}
    @GetMapping("/attachments/{fileId}/download") @PreAuthorize("hasAnyAuthority('TICKET_VIEW_OWN','TICKET_VIEW_DEPARTMENT')")
    public ResponseEntity<FileSystemResource> download(Authentication a,@PathVariable long id,@PathVariable long fileId){var f=service.download(a,id,fileId);return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM).header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(f.name(),StandardCharsets.UTF_8).build().toString()).header("X-Content-Type-Options","nosniff").cacheControl(CacheControl.noStore()).body(new FileSystemResource(f.path()));}
    @DeleteMapping("/attachments/{fileId}") @PreAuthorize("hasAuthority('TICKET_COMMENT')")
    public ApiResponse<Void> delete(Authentication a,@PathVariable long id,@PathVariable long fileId){service.delete(a,id,fileId);return ok(null);}
}
