import { useRef } from 'react';
import { Download } from 'lucide-react';
import { QRCodeSVG } from 'qrcode.react';
import { toast } from 'sonner';
import { Button } from '@/components/ui/button';

const PNG_SIZE = 400;

/** Draws the QR code on a canvas and offers it as a PNG file. */
function downloadPng(svg: SVGSVGElement, fileName: string) {
  const image = new Image();
  image.onload = () => {
    const canvas = document.createElement('canvas');
    canvas.width = canvas.height = PNG_SIZE;
    const context = canvas.getContext('2d');
    if (!context) return;
    context.fillStyle = '#ffffff';
    context.fillRect(0, 0, PNG_SIZE, PNG_SIZE);
    context.drawImage(image, 0, 0, PNG_SIZE, PNG_SIZE);
    const link = document.createElement('a');
    link.download = fileName;
    link.href = canvas.toDataURL('image/png');
    link.click();
    toast.success('QR code downloaded');
  };
  image.src = 'data:image/svg+xml;base64,' + btoa(new XMLSerializer().serializeToString(svg));
}

export function QrCode({ url, code, size }: { url: string; code: string; size: number }) {
  const svg = useRef<SVGSVGElement>(null);
  return (
    <div className="flex flex-col items-center gap-3">
      <div className="p-3 bg-white rounded-lg shadow-xs border">
        <QRCodeSVG ref={svg} value={url} size={size} level="H" includeMargin title={`QR code for ${url}`} />
      </div>
      <Button variant="outline" size="sm" className="gap-1.5" onClick={() => svg.current && downloadPng(svg.current, `qr-${code}.png`)}>
        <Download className="h-3.5 w-3.5" /> Download PNG
      </Button>
    </div>
  );
}
