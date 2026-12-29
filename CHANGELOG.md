# Changelog
All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]
### Added
- `SafeFiles`, for writing a file whole or not at all and for setting damaged files aside
- `LocalizedStrings`, for a plugin's messages in code that also runs without the plugin loaded
- `Nested`, for taking apart objects and lists in what a `Schema` read
- Plugins with no `main-class`, which only bring the files in their folder
- `LongIntMap`, a map from long keys to int values without boxing, moved here from Ikala-Graphics, with `remove`
- Install, Home, cache and instance folders (`AppPaths`), with `--home`, `--cache` and `--instance` options and an
  `app.yml` that names the application
- Version bounds for dependencies and soft dependencies in `plugin.yml`, such as `Factory-Core >=0.1.0 <0.2.0`
- Added logging for issues with creating resource folders
- Included Mockito for testing
- Added auto-formatter and code cleanup tool to the build process to enforce standards
- Commands as a specialized form of Events

### Changed
- The install folder is never written to: plugin configs are layered from the jar, the shipped `config/` file and
  overrides in the Home, saving writes only the changes to the Home, a `config.defaults.yml` beside it lists every
  default for reference, and logs and the last plugin versions go in the Home
- `plugins/` and `libs/` are found next to the jar rather than in the working directory
- Updated resource loader to use SLF4j string formatting
- Changed plugin commands to use lists instead of arrays
- Unregistering a listener waits for its running handler, up to a second, and an event being dispatched skips
  listeners unregistered since

### Removed
- AVLTreeMap class

## [0.5.0] - 2023-05-31
### Added
- Ability to add stages to run as part of the core loop
- Utility for reading in a file as a string
- Cancelable events
- Custom scripting language
- New methods to the Plugin class, including a breaking change of requiring a name

### Changed
- Updated build system to gradle
- Change the main threads classloader to be able to read from plugin jars
- Allow registering of classes with the scripting engine to expose methods
- Synchronized singleton access methods

### Removed
- Task manager

## [0.4.0] - 2021-09-08
### Added
- gson bundled in for use in plugins
- Slf4j logger backed by log4j2

### Changed
- Bundle library javadocs into javadoc output jar
- Stop sending logs through the event system

### Removed
- Logging package

## [0.3.0] - 2021-08-31
### Added
- Plugin folder utilities
- Licenses bundled into builds
- Command line entry point with help text
- Plugin management from command line
- AVL Tree Map data structure

### Changed
- Disabling and unloading plugins recursively

### Removed
- ArrayOperations util
- Permissions package (moved to a plugin)

## [0.2.0] - 2021-08-02
### Added
- Cyclic plugin dependency resolution
- Changed plugin yaml file entries
- Event testing utility
- Changelog

### Changed
- Plugin dependencies now load first, and besides that load order is randomized
- Plugin management is now done using plugin names, not plugin objects directly

## [0.1.0] - 2021-06-10
### Added
- Added Lombok, bundled in for use in plugins
- Logger factory, log annotations

### Changed
- Made Plugin an abstract class, added default methods
- Versioned jar output
- Standardized library folder structure
- Extract name and versions out of plugins

### Removed
- Console GUI

## [0.0.1] - 2019-05-03
### Added
- Event system
- Logging
- Scripting Engine class
- Utilities
	- Array operations
	- Binary Tree
	- File utils
	- Safe resource loading
	- System properties
- Permissions
- Localization

### Changed
- Switched to Semantic Versioning