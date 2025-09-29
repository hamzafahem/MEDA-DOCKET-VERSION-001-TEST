package com.example.docket_medaf.Controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@Slf4j
public class PageController {

    @GetMapping("/")
    public String getMethodName() {
        return "BackUp";
    }

    @GetMapping("/test")
    public String metestd() {
        return "test";
    }

    @GetMapping("/naa")
    public String errorPagfe() {
        return "naa";
    }

    @GetMapping("/dd")
    public String Login() {
        return "Gestion_des_Statuts";
    }

    @GetMapping("/ee")
    public String ee() {
        return "14-09";
    }

    @GetMapping("/ff")
    public String ree() {
        return "15-09";
    }

    @GetMapping("/oo")
    public String reHe() {
        return "16-09";
    }

    @GetMapping("/tt")
    public String reTHe() {
        return "17-09";
    }

    @GetMapping("/ind")
    public String IND() {
        return "ind";
    }

    @GetMapping("/imp")
    public String Dockets_Excel_Import() {
        return "Dockets_Excel_Import";
    }

    @GetMapping("/data")
    public String data() {
        return "data";
    }

    @GetMapping("/s")
    public String Status() {
        return "Status";
    }

    @GetMapping("/DocumentCrud")
    public String DocumentCrud() {
        return "DocumentCrud";
    }

    @GetMapping("/fileDock")
    public String fileDock() {
        return "fileDock";
    }

}
