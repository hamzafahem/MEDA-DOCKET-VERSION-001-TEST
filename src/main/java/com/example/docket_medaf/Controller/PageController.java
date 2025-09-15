package com.example.docket_medaf.Controller;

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
        return "Login";
    }

    @GetMapping("/med")
    public String med() {
        return "med";
    }

    @GetMapping("/test")
    public String metestd() {
        return "test";
    }

    @GetMapping("/bono")
    public String hhhh() {
        return "bono";
    }

    @GetMapping("/naa")
    public String errorPagfe() {
        return "naa";
    }

    @GetMapping("/rec")
    public String recherche() {
        return "recherche";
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

    @GetMapping("/20")
    public String tttt() {
        return "20-20";
    }

    @GetMapping("/ind")
    public String IND() {
        return "ind";
    }
}
