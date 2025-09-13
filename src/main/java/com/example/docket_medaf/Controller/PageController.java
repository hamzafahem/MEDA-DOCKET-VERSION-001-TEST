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
        return "Gestion_des_Statuts";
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

}
