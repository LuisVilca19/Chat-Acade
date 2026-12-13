import { z } from 'zod';

export const sectionSchema = z.object({
  title: z.string().min(1).max(160),
  content: z.string().min(1).max(20000)
});

export const specSchema = z.object({
  template: z.enum(['formal', 'casual']).default('formal'),
  format: z.enum(['pdf']).default('pdf'),
  title: z.string().min(1).max(200),
  subtitle: z.string().max(200).default(''),
  workType: z.string().max(120).default('Informe técnico'),
  course: z.string().max(120).default(''),
  teacher: z.string().max(160).default(''),
  students: z.string().max(200).default(''),
  period: z.string().max(40).default(''),
  place: z.string().max(120).default('Ilo, Moquegua — Perú'),
  date: z.string().max(40).default(''),
  sections: z.array(sectionSchema).min(1).max(20)
});

export const sampleSpec = {
  template: 'formal',
  format: 'pdf',
  title: 'Prueba de compilación',
  subtitle: 'Servidor de informes Trazo',
  workType: 'Informe técnico',
  course: 'IS-724',
  teacher: 'Docente de prueba',
  students: 'Luis Vilca',
  period: '2026-2',
  place: 'Ilo, Moquegua — Perú',
  date: '13/12/2026',
  sections: [
    {
      title: 'Introducción',
      content:
        'Este documento es una prueba del servidor de compilación.\n\n' +
        '- El servidor recibe una ficha estructurada.\n' +
        '- Copia la plantilla LaTeX y escribe las secciones.\n' +
        '- Ejecuta latexmk y devuelve el PDF.'
    },
    {
      title: 'Desarrollo',
      content:
        'El flujo usa **Node.js** para recibir la ficha, **LaTeX** para el formato ' +
        'y **latexmk** para compilar. Si este PDF se genera, la base del servidor funciona.'
    },
    {
      title: 'Conclusiones',
      content:
        'La compilación automática quedó validada. El siguiente paso es conectar el ' +
        'modelo de IA para generar el outline y las secciones.'
    }
  ]
};
