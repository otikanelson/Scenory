/**
 * Configuration objects for customizing template components.
 * <p>
 * This package provides configuration classes that act as builders for template components,
 * allowing developers to customize template behavior, styling, and dimensions without
 * modifying template code directly.
 * </p>
 * 
 * <h2>Configuration Classes:</h2>
 * <ul>
 *   <li>{@code PanelConfig} - Base configuration for panel templates</li>
 *   <li>{@code ToolsPanelConfig} - Configuration for tools panel templates</li>
 *   <li>{@code TimelinePanelConfig} - Configuration for timeline panel templates</li>
 *   <li>{@code StatusPanelConfig} - Configuration for status bar templates</li>
 * </ul>
 * 
 * <h2>Usage Pattern:</h2>
 * <pre>{@code
 * ToolsPanelConfig config = ToolsPanelConfig.builder()
 *     .toolSpacing(4)
 *     .showLabels(true)
 *     .build();
 * 
 * ToolsPanelTemplate panel = new ToolsPanelTemplate(config);
 * }</pre>
 * 
 * @since 1.0
 */
package com.example.scenory.view.templates.config;
