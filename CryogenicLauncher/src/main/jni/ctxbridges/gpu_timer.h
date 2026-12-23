#ifndef CRYO_GPU_TIMER_H
#define CRYO_GPU_TIMER_H

/** em volta do eglSwapBuffers, na thread que desenha */
void cryo_gpu_timer_frame_end(void);
void cryo_gpu_timer_frame_begin(void);
/** o mesmo para o Mesa sem janela (Zink, Turnip, Freedreno, Panfrost) */
void cryo_gpu_timer_osm_frame_end(void* context);
void cryo_gpu_timer_osm_frame_begin(void* context);

#endif
