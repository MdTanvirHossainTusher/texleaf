package com.tesseract.texleaf.service;

import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class TemplateService {

    public record Template(String mainFile, Map<String, String> files) {}

    public Template get(String name) {
        return switch (name == null ? "article" : name) {
            case "blank" -> new Template("main.tex", Map.of("main.tex", ""));
            case "report" -> new Template("main.tex", Map.of("main.tex", REPORT, "references.bib", BIB));
            case "beamer" -> new Template("main.tex", Map.of("main.tex", BEAMER));
            default -> new Template("main.tex", Map.of("main.tex", ARTICLE, "references.bib", BIB));
        };
    }

    private static final String ARTICLE = """
            \\documentclass{article}
            \\usepackage[utf8]{inputenc}
            \\usepackage{amsmath}
            \\usepackage{graphicx}

            \\title{My Article}
            \\author{Your Name}
            \\date{\\today}

            \\begin{document}

            \\maketitle

            \\begin{abstract}
            A short summary of the work.
            \\end{abstract}

            \\section{Introduction}
            Hello, \\LaTeX! Here is an inline equation: $e^{i\\pi} + 1 = 0$.

            \\section{Method}
            \\begin{equation}
              \\int_0^\\infty e^{-x^2}\\,dx = \\frac{\\sqrt{\\pi}}{2}
            \\end{equation}

            \\section{Conclusion}
            Write your conclusions here.

            \\end{document}
            """;

    private static final String REPORT = """
            \\documentclass{report}
            \\usepackage[utf8]{inputenc}
            \\usepackage{amsmath}

            \\title{Project Report}
            \\author{Your Name}
            \\date{\\today}

            \\begin{document}

            \\maketitle
            \\tableofcontents

            \\chapter{Introduction}
            Start writing here.

            \\chapter{Results}
            And here.

            \\end{document}
            """;

    private static final String BEAMER = """
            \\documentclass{beamer}
            \\usetheme{Madrid}

            \\title{My Presentation}
            \\author{Your Name}
            \\date{\\today}

            \\begin{document}

            \\frame{\\titlepage}

            \\begin{frame}{Outline}
              \\tableofcontents
            \\end{frame}

            \\section{Introduction}
            \\begin{frame}{Introduction}
              \\begin{itemize}
                \\item First point
                \\item Second point
              \\end{itemize}
            \\end{frame}

            \\end{document}
            """;

    private static final String BIB = """
            @article{knuth1984,
              author  = {Donald E. Knuth},
              title   = {Literate Programming},
              journal = {The Computer Journal},
              year    = {1984},
              volume  = {27},
              number  = {2},
              pages   = {97--111}
            }
            """;
}
