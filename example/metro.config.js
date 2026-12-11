const path = require('path');
const { getDefaultConfig, mergeConfig } = require('@react-native/metro-config');

const root = path.resolve(__dirname, '..');
const pkg = require('../package.json');
const defaultConfig = getDefaultConfig(__dirname);

module.exports = mergeConfig(defaultConfig, {
  watchFolders: [root],
  resolver: {
    extraNodeModules: {
      [pkg.name]: root,
    },
    nodeModulesPaths: [
      path.resolve(__dirname, 'node_modules'),
      path.resolve(root, 'node_modules'),
    ],
    unstable_enablePackageExports: true,
    unstable_conditionNames: [
      'react-native-health-connect-exercise-source',
      'react-native',
      'require',
      'import',
      'default',
    ],
  },
});
