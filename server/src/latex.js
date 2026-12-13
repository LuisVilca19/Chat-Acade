import fs from 'node:fs/promises';
import path from 'node:path';
import { execFile } from 'node:child_process';
import { promisify } from 'node:util';
import { fileURLToPath } from 'node:url';

const execFileAsync = promisify(execFile);
const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(__dirname, '..');
const TEMPLATES = path.join(ROOT, 'templates');

const latexMap = {
  '\\': '\\textbackslash{}',
  '{': '\\{',
  '}': '\\}',
  '%': '\\%',
  '&': '\\&',
  '_': '\\_',
  '#': '\\#',
  '$': '\\$',
  '~': '\\textasciitilde{}',
  '^': '\\textasciicircum{}'
};

export function escapeLatex(value) {
  return String(value ?? '').replace(/[\\{}%&_#$~^]/g, (char) => latexMap[char]);
}

function inline(text) {
  let value = escapeLatex(text);
  value = value.replace(/\*\*(.+?)\*\*/g, '\\textbf{$1}');
  value = value.replace(/(^|[^*])\*([^*]+?)\*(?!\*)/g, '$1\\textit{$2}');
  return value;
}

function markdownToLatex(text) {
  const lines = String(text ?? '').replace(/\r\n/g, '\n').split('\n');
  const output = [];
  let inList = false;

  const closeList = () => {
    if (inList) {
      output.push('\\end{itemize}');
      inList = false;
    }
  };

  for (const raw of lines) {
    const line = raw.trimEnd();
    if (/^\s*[-*]\s+/.test(line)) {
      if (!inList) {
        output.push('\\begin{itemize}');
        inList = true;
      }
      output.push(`  \\item ${inline(line.replace(/^\s*[-*]\s+/, ''))}`);
      continue;
    }

    closeList();

    if (/^###\s+/.test(line)) {
      output.push(`\\subsubsection{${inline(line.replace(/^###\s+/, ''))}}`);
    } else if (/^##\s+/.test(line)) {
      output.push(`\\subsection{${inline(line.replace(/^##\s+/, ''))}}`);
    } else if (/^#\s+/.test(line)) {
      output.push(`\\subsection*{${inline(line.replace(/^#\s+/, ''))}}`);
    } else if (line.trim() === '') {
      output.push('');
    } else {
      output.push(inline(line));
    }
  }

  closeList();
  return output.join('\n').replace(/\n{3,}/g, '\n\n');
}

function fillCover(mainTex, spec) {
  const fallbackDate = new Date().toLocaleDateString('es-PE', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric'
  });
  const cover = {
    institucion: 'Universidad Nacional de Moquegua',
    facultad: 'Facultad de Ingeniería',
    titulo: spec.title,
    subtitulo: spec.subtitle,
    tipoTrabajo: spec.workType,
    curso: spec.course,
    docente: spec.teacher,
    autor: spec.students,
    semestre: spec.period,
    periodo: spec.period,
    lugar: spec.place,
    fecha: spec.date || fallbackDate
  };

  let result = mainTex;
  for (const [name, value] of Object.entries(cover)) {
    const pattern = new RegExp(`\\\\newcommand\\{\\\\${name}\\}\\{[^}]*\\}`);
    if (pattern.test(result)) {
      result = result.replace(
        pattern,
        `\\newcommand{\\${name}}{${escapeLatex(value)}}`
      );
    }
  }
  return result;
}

async function writeSections(workDir, sections) {
  const sectionsDir = path.join(workDir, 'secciones');
  await fs.mkdir(sectionsDir, { recursive: true });

  const inputs = [];
  for (const [index, section] of sections.entries()) {
    const slug = `seccion-${String(index + 1).padStart(2, '0')}`;
    const body = [
      `\\seccion{${escapeLatex(section.title)}}`,
      '',
      markdownToLatex(section.content),
      ''
    ].join('\n');
    await fs.writeFile(path.join(sectionsDir, `${slug}.tex`), body, 'utf8');
    inputs.push(`\\input{secciones/${slug}}`);
  }

  const mainPath = path.join(workDir, 'main.tex');
  let main = await fs.readFile(mainPath, 'utf8');
  if (!main.includes('\\end{document}')) {
    throw new Error('La plantilla no contiene \\end{document}.');
  }
  main = main.replace(
    '\\end{document}',
    `${inputs.join('\n')}\n\n\\end{document}`
  );
  await fs.writeFile(mainPath, main, 'utf8');
}

export async function compileReport({ spec, workDir, outPdf }) {
  const templateDir = path.join(TEMPLATES, spec.template);
  await fs.cp(templateDir, workDir, { recursive: true });

  const mainPath = path.join(workDir, 'main.tex');
  const main = await fs.readFile(mainPath, 'utf8');
  await fs.writeFile(mainPath, fillCover(main, spec), 'utf8');
  await writeSections(workDir, spec.sections);

  try {
    await execFileAsync(
      'latexmk',
      ['-pdf', '-interaction=nonstopmode', '-halt-on-error', 'main.tex'],
      {
        cwd: workDir,
        timeout: 120_000,
        windowsHide: true,
        maxBuffer: 20 * 1024 * 1024
      }
    );
  } catch (error) {
    const log = await fs
      .readFile(path.join(workDir, 'main.log'), 'utf8')
      .catch(() => '');
    const failure = new Error('No se pudo compilar el documento con LaTeX.');
    failure.logTail = log.slice(-6000);
    failure.cause = error;
    throw failure;
  }

  const generatedPdf = path.join(workDir, 'main.pdf');
  await fs.mkdir(path.dirname(outPdf), { recursive: true });
  await fs.copyFile(generatedPdf, outPdf);
  const stat = await fs.stat(outPdf);

  return {
    pdfBytes: stat.size,
    pdfUrl: `/files/${path.basename(outPdf)}`
  };
}
