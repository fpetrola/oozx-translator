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

package com.fpetrola.z80.bytecode.generators.helpers;

import com.fpetrola.z80.bytecode.generators.RoutineBytecodeGenerator;
import org.cojen.maker.*;

import java.util.function.Supplier;

public class WriteArrayVariable implements Variable {
  private final RoutineBytecodeGenerator routineByteCodeGenerator;
  private final Supplier<Object> variableSupplier;
  private final String bits;

  public WriteArrayVariable(RoutineBytecodeGenerator routineByteCodeGenerator, Supplier<Object> variableSupplier1, String bits) {
    this.routineByteCodeGenerator = routineByteCodeGenerator;
    variableSupplier = variableSupplier1;
    this.bits = bits;
  }

  @Override
  public Variable set(Object o) {
    invokeWMem(o, variableSupplier.get());
    return null;
  }

  private void invokeWMem(Object o, Object variable) {
    routineByteCodeGenerator.writeVariableToMemory(o, variable, bits);
  }

  @Override
  public ClassMaker makerType() {
    return null;
  }

  @Override
  public String name() {
    return null;
  }

  @Override
  public Variable name(String s) {
    return null;
  }

  @Override
  public Variable signature(Object... objects) {
    return null;
  }

  @Override
  public AnnotationMaker addAnnotation(Object o, boolean b) {
    return null;
  }

  @Override
  public Variable clear() {
    return null;
  }

  @Override
  public Variable setExact(Object o) {
    return null;
  }

  @Override
  public Variable get() {
    return getVariable1(variableSupplier.get());
  }

  private Variable getVariable1(Object variable) {
    return routineByteCodeGenerator.getVariableFromMemory(variable, bits);
  }

  @Override
  public void ifTrue(Label label) {

  }

  @Override
  public void ifFalse(Label label) {

  }

  @Override
  public void ifEq(Object o, Label label) {
    get().ifEq(o, label);
  }

  @Override
  public void ifNe(Object o, Label label) {
    get().ifNe(o, label);
  }

  @Override
  public void ifLt(Object o, Label label) {
    get().ifLt(o, label);
  }

  @Override
  public void ifGe(Object o, Label label) {
    get().ifGe(o, label);
  }

  @Override
  public void ifGt(Object o, Label label) {
    get().ifGt(o, label);
  }

  @Override
  public void ifLe(Object o, Label label) {
    get().ifLe(o, label);
  }

  @Override
  public void switch_(Label label, int[] ints, Label... labels) {

  }

  @Override
  public void switch_(Label label, String[] strings, Label... labels) {

  }

  @Override
  public void switch_(Label label, Enum<?>[] enums, Label... labels) {

  }

  @Override
  public void switch_(Label label, Object[] objects, Label... labels) {

  }

  @Override
  public void inc(Object o) {
    Object variable = variableSupplier.get();
    invokeWMem(getVariable1(variable).add(o), variable);
  }

  @Override
  public void dec(Object o) {
    throw new UnsupportedOperationException();
  }

  @Override
  public Variable add(Object o) {
    return get().add(o);
  }

  @Override
  public Variable sub(Object o) {
    return get().sub(o);
  }

  @Override
  public Variable mul(Object o) {
    return null;
  }

  @Override
  public Variable div(Object o) {
    return null;
  }

  @Override
  public Variable rem(Object o) {
    return null;
  }

  @Override
  public Variable eq(Object o) {
    return null;
  }

  @Override
  public Variable ne(Object o) {
    return null;
  }

  @Override
  public Variable lt(Object o) {
    return null;
  }

  @Override
  public Variable ge(Object o) {
    return null;
  }

  @Override
  public Variable gt(Object o) {
    return null;
  }

  @Override
  public Variable le(Object o) {
    return null;
  }

  @Override
  public Variable instanceOf(Object o) {
    return null;
  }

  @Override
  public Variable cast(Object o) {
    return null;
  }

  @Override
  public Variable not() {
    return null;
  }

  @Override
  public Variable and(Object o) {
    return get().and(o);
  }

  @Override
  public Variable or(Object o) {
    return get().or(o);
  }

  @Override
  public Variable xor(Object o) {
    return get().xor(o);
  }

  @Override
  public Variable shl(Object o) {
    return null;
  }

  @Override
  public Variable shr(Object o) {
    return null;
  }

  @Override
  public Variable ushr(Object o) {
    return null;
  }

  @Override
  public Variable neg() {
    return null;
  }

  @Override
  public Variable com() {
    return null;
  }

  @Override
  public Variable box() {
    return null;
  }

  @Override
  public Variable unbox() {
    return null;
  }

  @Override
  public Variable alength() {
    return null;
  }

  @Override
  public Variable aget(Object o) {
    return null;
  }

  @Override
  public void aset(Object o, Object o1) {

  }

  @Override
  public Field field(String s) {
    return null;
  }

  @Override
  public Variable invoke(String s, Object... objects) {
    return null;
  }

  @Override
  public Variable invoke(Object o, String s, Object[] objects, Object... objects1) {
    return null;
  }

  @Override
  public Variable methodHandle(Object o, String s, Object... objects) {
    return null;
  }

  @Override
  public Bootstrap indy(String s, Object... objects) {
    return null;
  }

  @Override
  public Bootstrap condy(String s, Object... objects) {
    return null;
  }

  @Override
  public void throw_() {

  }

  @Override
  public void monitorEnter() {

  }

  @Override
  public void monitorExit() {

  }

  @Override
  public void synchronized_(Runnable runnable) {

  }

  @Override
  public MethodMaker methodMaker() {
    return routineByteCodeGenerator.mm;
  }

  @Override
  public Type type() {
    return Type.from(int.class);
  }

  @Override
  public Class<?> boxedType() {
    return Integer.class;
  }

  @Override
  public Class<?> unboxedType() {
    return int.class;
  }

  @Override
  public Field arrayAccess(Object index) {
    throw new UnsupportedOperationException();
  }

  @Override
  public Variable cmp(Object value) {
    throw new UnsupportedOperationException();
  }

  @Override
  public Variable cmpg(Object value) {
    throw new UnsupportedOperationException();
  }

  @Override
  public Variable cmpl(Object value) {
    throw new UnsupportedOperationException();
  }
}
