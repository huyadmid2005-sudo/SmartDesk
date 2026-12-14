package com.smartdesk.report;
import com.smartdesk.common.response.ApiResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {
    private final ReportService service;
    public ReportController(ReportService service){this.service=service;}
    @GetMapping("/my-overview")
    public ApiResponse<?> my_overview(Authentication a,
        
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate fromDate,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate toDate){
        return ApiResponse.success("SUCCESS","Thành công.",service.myOverview(a,fromDate,toDate));
    }
    @GetMapping("/my-work")
    public ApiResponse<?> my_work(Authentication a,
        
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate fromDate,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate toDate){
        return ApiResponse.success("SUCCESS","Thành công.",service.myWork(a,fromDate,toDate));
    }
    @GetMapping("/overview")
    public ApiResponse<?> overview(Authentication a,
        @RequestParam(required=false) Long departmentId,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate fromDate,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate toDate){
        return ApiResponse.success("SUCCESS","Thành công.",service.overview(a,departmentId,fromDate,toDate));
    }
    @GetMapping("/by-status")
    public ApiResponse<?> by_status(Authentication a,
        @RequestParam(required=false) Long departmentId,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate fromDate,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate toDate){
        return ApiResponse.success("SUCCESS","Thành công.",service.breakdown(a,departmentId,fromDate,toDate,"status"));
    }
    @GetMapping("/by-department")
    public ApiResponse<?> by_department(Authentication a,
        @RequestParam(required=false) Long departmentId,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate fromDate,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate toDate){
        return ApiResponse.success("SUCCESS","Thành công.",service.breakdown(a,departmentId,fromDate,toDate,"department"));
    }
    @GetMapping("/by-agent")
    public ApiResponse<?> by_agent(Authentication a,
        @RequestParam(required=false) Long departmentId,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate fromDate,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate toDate){
        return ApiResponse.success("SUCCESS","Thành công.",service.breakdown(a,departmentId,fromDate,toDate,"agent"));
    }
    @GetMapping("/by-priority")
    public ApiResponse<?> by_priority(Authentication a,
        @RequestParam(required=false) Long departmentId,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate fromDate,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate toDate){
        return ApiResponse.success("SUCCESS","Thành công.",service.breakdown(a,departmentId,fromDate,toDate,"priority"));
    }
    @GetMapping("/trend")
    public ApiResponse<?> trend(Authentication a,
        @RequestParam(required=false) Long departmentId,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate fromDate,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate toDate){
        return ApiResponse.success("SUCCESS","Thành công.",service.breakdown(a,departmentId,fromDate,toDate,"trend"));
    }
    @GetMapping("/resolution-time")
    public ApiResponse<?> resolution_time(Authentication a,
        @RequestParam(required=false) Long departmentId,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate fromDate,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate toDate){
        return ApiResponse.success("SUCCESS","Thành công.",service.resolutionTime(a,departmentId,fromDate,toDate));
    }
    @GetMapping("/satisfaction")
    public ApiResponse<?> satisfaction(Authentication a,
        @RequestParam(required=false) Long departmentId,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate fromDate,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate toDate){
        return ApiResponse.success("SUCCESS","Thành công.",service.satisfaction(a,departmentId,fromDate,toDate));
    }
}
