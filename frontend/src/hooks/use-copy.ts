import { useState } from 'react';
import { toast } from 'sonner';

/** Copies text and remembers for two seconds what was copied, for the "Copied" state of buttons. */
export function useCopy() {
  const [copied, setCopied] = useState<string | null>(null);
  const copy = (text: string) =>
    navigator.clipboard.writeText(text).then(
      () => {
        setCopied(text);
        toast.success('Short link copied');
        setTimeout(() => setCopied(null), 2000);
      },
      () => toast.error('Could not copy to the clipboard')
    );
  return { copied, copy };
}
