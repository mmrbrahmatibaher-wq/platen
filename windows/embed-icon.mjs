// Writes Platen.ico into Platen.exe. Pure JS, so this runs on Linux CI without Wine.
import fs from 'fs';
import { createRequire } from 'module';

const require = createRequire((process.env.RESEDIT_ROOT || '/tmp/platen-resedit') + '/package.json');
const ResEdit = require('resedit');

const exePath = process.argv[2];
const icoPath = process.argv[3];
const exe = ResEdit.NtExecutable.from(fs.readFileSync(exePath), { ignoreCert: true });
const res = ResEdit.NtExecutableResource.from(exe);
const iconFile = ResEdit.Data.IconFile.from(fs.readFileSync(icoPath));
ResEdit.Resource.IconGroupEntry.replaceIconsForResource(
  res.entries,
  1,
  1033,
  iconFile.icons.map((item) => item.data),
);
res.outputResource(exe);
fs.writeFileSync(exePath, Buffer.from(exe.generate()));
console.log('embedded icon in', exePath);
