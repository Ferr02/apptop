import { Capacitor, registerPlugin } from '@capacitor/core';

/** Our own native plugin: android/.../GalleryPlugin.java. */
const Gallery = registerPlugin<{ save(options: { data: string; name: string; mimeType: string }): Promise<void> }>('Gallery');

/** Keeps a copy of a photo in the phone's gallery. Does nothing in a browser. */
export async function saveToGallery(photo: File): Promise<void> {
  if (!Capacitor.isNativePlatform()) return;
  const dataUrl = await new Promise<string>((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(reader.result as string);
    reader.onerror = () => reject(reader.error);
    reader.readAsDataURL(photo);
  });
  const type = photo.type || 'image/jpeg';
  const stamp = new Date().toISOString().replace(/[-:T]/g, '').slice(0, 14);
  await Gallery.save({
    data: dataUrl.slice(dataUrl.indexOf(',') + 1),
    name: `LoreApp_${stamp}.${type === 'image/png' ? 'png' : 'jpg'}`,
    mimeType: type
  });
}
