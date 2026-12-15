package com.blockchain.demo.web;

import java.io.IOException;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.blockchain.demo.service.ChainService;
import com.blockchain.demo.service.ChainService.ChainStatus;
import com.blockchain.demo.service.WorkService;
import com.blockchain.demo.web.dto.BatchRegisterResult;
import com.blockchain.demo.web.dto.ImportResult;
import com.blockchain.demo.web.dto.RegisterResult;
import com.blockchain.demo.web.dto.VerifyResult;
import com.blockchain.demo.web.dto.WorkView;

@RestController
@RequestMapping("/api")
public class WorkController {

    private final WorkService workService;
    private final ChainService chainService;

    public WorkController(WorkService workService, ChainService chainService) {
        this.workService = workService;
        this.chainService = chainService;
    }

    /** 上传确权文档，解析作品与图片 */
    @PostMapping("/docx/import")
    public ImportResult importDocx(@RequestParam("file") MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请上传 .docx 文档");
        }
        return workService.importDocx(file);
    }

    @GetMapping("/works")
    public List<WorkView> list() {
        return workService.list();
    }

    @GetMapping("/works/{id}")
    public WorkView get(@PathVariable Long id) {
        return workService.get(id);
    }

    @PostMapping("/works/{id}/register")
    public RegisterResult register(@PathVariable Long id) {
        return workService.register(id);
    }

    @PostMapping("/works/register-all")
    public BatchRegisterResult registerAll() {
        return workService.registerAll();
    }

    /** 上传图片验真 */
    @PostMapping("/verify")
    public VerifyResult verify(@RequestParam("file") MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请上传待验证图片");
        }
        return workService.verify(file.getBytes());
    }

    @GetMapping("/chain/status")
    public ChainStatus chainStatus() {
        return chainService.status();
    }
}
