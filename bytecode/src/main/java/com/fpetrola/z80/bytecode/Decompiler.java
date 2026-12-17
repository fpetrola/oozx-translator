/*
 *
 *  * Copyright (c) 2023-2025 Fernando Damian Petrola
 *  *
 *  * Licensed under the Apache License, Version 2.0 (the "License");
 *  * you may not use this file except in compliance with the License.
 *  * You may obtain a copy of the License at
 *  *
 *  *      http://www.apache.org/licenses/LICENSE-2.0
 *  *
 *  * Unless required by applicable law or agreed to in writing, software
 *  * distributed under the License is distributed on an "AS IS" BASIS,
 *  * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  * See the License for the specific language governing permissions and
 *  * limitations under the License.
 *
 */

package com.fpetrola.z80.bytecode;import com.fpetrola.z80.bytecode.decompile.SimpleBytecodeProvider;
import com.fpetrola.z80.bytecode.decompile.SimpleResultSaverFor;
import org.jetbrains.java.decompiler.main.Fernflower;
import org.jetbrains.java.decompiler.main.decompiler.PrintStreamLogger;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.HashMap;
import java.util.List;
import java.util.regex.Pattern;

public class Decompiler {
  private SimpleResultSaverFor saver;
  private HashMap<String, Object> customProperties;
  private Fernflower fernflower;
  private SimpleBytecodeProvider bytecodeProvider;
  /** What Fernflower reports from WARN up: why a method or the whole class could not be decompiled. */
  private final ByteArrayOutputStream log = new ByteArrayOutputStream();
  private static final Pattern FAILED_METHOD = Pattern.compile("\\$([0-9A-F]+) ?\\(\\)[IV] couldn't be decompiled");

  public Decompiler() {
    saver = new SimpleResultSaverFor();
    customProperties = createCustomProperties();
    bytecodeProvider = new SimpleBytecodeProvider();
    PrintStreamLogger logger = new PrintStreamLogger(new PrintStream(log));
    logger.setSeverity(org.jetbrains.java.decompiler.main.extern.IFernflowerLogger.Severity.WARN);
    fernflower = new Fernflower(bytecodeProvider, saver, customProperties, logger);
  }

  private static HashMap<String, Object> createCustomProperties() {
    HashMap<String, Object> customProperties = new HashMap<>();
    customProperties.put("lit", "1");
    customProperties.put("asc", "1");
    // seconds per method: past them Fernflower reports the method as not decompiled, and its routine is split; a loop head cannot be, and Sir Fred's main loop ($9F25, 22K) takes minutes on a busy machine. On JDK 20+ Thread.stop throws into that same report and the thread runs on until System.exit anyway, so a long limit burns no more than a short one
    customProperties.put("mpm", "600");

    return customProperties;
  }

  /** The source, or null when Fernflower gave up on the whole class; {@link #undecompiledMethods()} and {@link #warnings()} say why. */
  public String decompile() {
    fernflower.decompileContext();
    return saver.getContent();
  }

  /** The routines whose methods Fernflower could not decompile, from its log: it names them whether it then wrote the class with a marker or gave up. */
  public List<Integer> undecompiledMethods() {
    return FAILED_METHOD.matcher(log.toString()).results().map(m -> Integer.parseInt(m.group(1), 16)).distinct().toList();
  }

  public String warnings() {
    String text = log.toString();
    return text.length() > 20000 ? text.substring(0, 20000) + "\n..." : text;
  }

  /** Fernflower reads a class version past Java 8 as Java 1.4 and leaves its lambdas as they are, and fails on loops with several entries and on giant methods. */
  public void addClass(byte[] bytecode, File source) {
    byte[] asJava8 = SingleEntryLoops.of(MethodPieces.of(SingleEntryLoops.of(bytecode)));
    asJava8[7] = (byte) Math.min(asJava8[7], 52);
    bytecodeProvider.addBytecode(source.getAbsolutePath(), asJava8);
    fernflower.getStructContext().addSpace(source, true);
  }
}
