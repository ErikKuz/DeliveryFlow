package com.deliveryflow.delivery.Administrator;

import java.util.List;
import java.util.UUID;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RequestMapping("/api/v1/admin")
@RestController
public class AdminController{

    private AdminService AS;

    public AdminController(AdminService AS){this.AS=AS;}

    @GetMapping("/staff-applications")
    public ResponseEntity<List<StaffApplicationSummary>> showAllWaitAppliction(){
        return ResponseEntity.ok().body(AS.showAllWaitApplication());
    }

    @GetMapping("/staff-applications/{applicationId}")
    public ResponseEntity<StaffApplicationDetails> showInfoAboutCandidate(@PathVariable("applicationId") UUID id){
        return ResponseEntity.ok().body(AS.showInfoAboutCandidate(id));
    }

    @PostMapping("/staff-applications/{applicationId}/approve")
    public ResponseEntity<Void> ApproveApplication(@PathVariable("applicationId")UUID id,
            @AuthenticationPrincipal Jwt jwt){
        AS.ApproveApplication(id,UUID.fromString(jwt.getSubject()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/staff-applications/{applicationId}/reject")
    public ResponseEntity<Void> RejectApplication(@PathVariable("applicationId") UUID id,
            @AuthenticationPrincipal Jwt jwt){
        AS.RejectedApplication(id,UUID.fromString(jwt.getSubject()));
        return ResponseEntity.noContent().build();
    }

}
