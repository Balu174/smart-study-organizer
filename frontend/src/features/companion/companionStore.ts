import { create } from 'zustand';

interface CompanionUi {
  open: boolean;
  /** Set by practice and exam screens while a graded attempt is running; the server then tells the tutor "hints only". */
  gradedAttemptActive: boolean;
  /** What the next conversation is about (a lesson, a question…). */
  context: { type: string; id: string } | null;
  setOpen: (open: boolean) => void;
  toggle: () => void;
  setGraded: (active: boolean) => void;
  openAbout: (type: string, id: string) => void;
}

export const useCompanionUi = create<CompanionUi>((set) => ({
  open: false,
  gradedAttemptActive: false,
  context: null,
  setOpen: (open) => set({ open }),
  toggle: () => set((s) => ({ open: !s.open })),
  setGraded: (gradedAttemptActive) => set({ gradedAttemptActive }),
  openAbout: (type, id) => set({ open: true, context: { type, id } }),
}));
