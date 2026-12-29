package com.seckmet.legends.room.exposition;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Les liens d'invitation /s/CODE sont gérés par Angular. */
@Controller
class SpaController {

    @GetMapping("/s/{code}")
    String room() {
        return "forward:/index.html";
    }
}
