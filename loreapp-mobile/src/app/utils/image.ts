import { t } from '../i18n/i18n';

/** Same limit as the server. */
export const MAX_PHOTOS_PER_EVENT = 10;

/**
 * Photos are shrunk before they are uploaded: a phone picture of 5-10 MB becomes a few hundred KB.
 * Drawing them on a canvas also drops every piece of metadata (GPS position, camera...), and
 * `imageOrientation: 'from-image'` applies the rotation the phone stored, so it is not lost.
 */
async function decode(file: File): Promise<ImageBitmap> {
  try {
    return await createImageBitmap(file, { imageOrientation: 'from-image' });
  } catch {
    throw new Error(t('errors.photoFormat'));
  }
}

function toJpeg(bitmap: ImageBitmap, maxSide: number, quality: number): Promise<Blob> {
  const scale = Math.min(1, maxSide / Math.max(bitmap.width, bitmap.height));
  const canvas = document.createElement('canvas');
  canvas.width = Math.max(1, Math.round(bitmap.width * scale));
  canvas.height = Math.max(1, Math.round(bitmap.height * scale));
  canvas.getContext('2d')!.drawImage(bitmap, 0, 0, canvas.width, canvas.height);

  return new Promise((resolve, reject) =>
    canvas.toBlob(
      blob => (blob ? resolve(blob) : reject(new Error(t('errors.photoPrepare')))),
      'image/jpeg',
      quality
    )
  );
}

export async function resizeToJpeg(file: File, maxSide = 1600, quality = 0.82): Promise<Blob> {
  const bitmap = await decode(file);
  try {
    return await toJpeg(bitmap, maxSide, quality);
  } finally {
    bitmap.close();
  }
}

/** The picture to upload plus a tiny one to show in the form (the original can be many megapixels). */
export async function prepareImage(file: File): Promise<{ upload: Blob; preview: Blob }> {
  const bitmap = await decode(file);
  try {
    const [upload, preview] = await Promise.all([toJpeg(bitmap, 1600, 0.82), toJpeg(bitmap, 240, 0.7)]);
    return { upload, preview };
  } finally {
    bitmap.close();
  }
}
