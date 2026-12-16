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

package com.fpetrola.z80.instructions.tests;

import com.fpetrola.z80.base.ManualBytecodeGenerationTest;
import com.fpetrola.z80.bytecode.examples.RemoteZ80Translator;
import com.fpetrola.z80.routines.CodeVersions;
import com.fpetrola.z80.blocks.Block;
import com.fpetrola.z80.routines.Routine;
import com.fpetrola.z80.routines.RoutineManager;
import com.fpetrola.z80.se.SymbolicExecutionAdapter;
import io.exemplary.guice.Modules;
import io.exemplary.guice.TestRunner;
import jakarta.inject.Inject;
import org.junit.Assert;
import java.util.Map;
import java.util.Set;
import org.junit.Ignore;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

import static com.fpetrola.z80.registers.RegisterName.*;

@SuppressWarnings("ALL")
@RunWith(TestRunner.class)
@Modules(RoutinesModule.class)
public class RoutinesTests extends ManualBytecodeGenerationTest {

  private final RoutinesDriverConfigurator configurator;

  @Inject
  public RoutinesTests(RoutinesDriverConfigurator configurator) {
    super(configurator);
    this.configurator = configurator;
  }

  public SymbolicExecutionAdapter getSymbolicExecutionAdapter() {
    return ((RoutinesDriverConfigurator) driverConfigurator).symbolicExecutionAdapter;
  }

  @Test
  public void callingSimpleRoutine() {
    setUpMemory();
    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(2)));
        add(Call(t(), c(5)));
        add(Ld(r(B), c(3)));
        add(Ret(t()));
        add(Ld(r(C), c(4)));

        add(Ld(r(D), c(5)));
        add(Ret(t()));
      }
    };

    stepUntilComplete();

    String resultingJava = generateAndDecompile();
    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.A = 2;
              this.$5();
              this.B = 3;
           }

           public void $5() {
              this.D = 5;
           }
        }
        """, resultingJava);


    List<Routine> routines = getRoutineManager().getRoutines();

    Assert.assertEquals(2, routines.size());

    assertBlockAddresses(routines.get(0).getBlocks().get(0), 0, 3);
    assertBlockAddresses(routines.get(1).getBlocks().get(0), 5, 6);
  }

  protected void stepUntilComplete() {
    getRoutineManager().externalEntries.add(0);
    getSymbolicExecutionAdapter().stepUntilComplete(this, getState(), 0, 0, 0x10000);
  }

  /** Each routine's first and last address, in address order. */
  private static String layout(List<Routine> routines) {
    return routines.stream().sorted(java.util.Comparator.comparingInt(Routine::getStartAddress)).map(routine -> routine.getStartAddress() + "-" + routine.getEndAddress()).collect(java.util.stream.Collectors.joining(" "));
  }

  private void assertBlockAddresses(Block block, int start, int end) {
    Assert.assertEquals(start, block.getRangeHandler().getStartAddress());
    Assert.assertEquals(end, block.getRangeHandler().getEndAddress());
  }

  @Test
  public void callingSimpleRoutineWithContinuation() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(B), c(2)));
        add(Call(t(), c(3)));
        add(Ld(r(B), c(3)));

        add(Ld(r(D), r(B)));
        add(Ret(t()));
      }
    };

    stepUntilComplete();

    List<Routine> routines = getRoutineManager().getRoutinesInDepth();
    String resultingJava = generateAndDecompile();
    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.B = 2;
              this.$3();
              this.B = 3;
              this.$3();
           }

           public void $3() {
              this.D = this.B;
           }
        }
        """, resultingJava);


    Assert.assertEquals(2, routines.size());

    Routine routine0 = routines.get(0);
    Assert.assertEquals(1, routine0.getBlocks().size());

    assertBlockAddresses(routine0.getBlocks().get(0), 0, 2);
    assertBlockAddresses(routines.get(1).getBlocks().get(0), 3, 4);
  }


  @Test
  public void multipleInnerRoutinesWithContinuation() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(1)));
        add(Call(t(), c(5)));
        add(Ld(r(B), c(2)));
        add(Call(t(), c(7)));
        add(Ld(r(C), c(3)));

        add(Ld(r(D), c(4)));
        add(Ret(t()));

        add(Ld(r(E), c(5)));
        add(Ret(t()));
      }
    };

    stepUntilComplete();

    String resultingJava = generateAndDecompile();
    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.A = 1;
              this.$5();
              this.B = 2;
              this.$7();
              this.C = 3;
              this.$5();
           }

           public void $5() {
              this.D = 4;
           }

           public void $7() {
              this.E = 5;
           }
        }
        """, resultingJava);


    List<Routine> routines = getRoutineManager().getRoutinesInDepth();


    Assert.assertEquals(3, routines.size());
    Routine routine0 = routines.get(0);
    assertBlockAddresses(routine0.getBlocks().get(0), 0, 4);

    Routine routine1 = routines.get(1);
    Routine routine2 = routines.get(2);
    assertBlockAddresses(routine2.getBlocks().get(0), 5, 6);
    assertBlockAddresses(routine1.getBlocks().get(0), 7, 8);
  }

  @Test
  public void interleavedRoutinesTest() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(1)));
        add(Call(t(), c(5)));
        add(Ld(r(B), c(2)));
        add(JP(c(7), t()));
        add(Ld(r(C), c(3)));

        add(Ld(r(D), c(4)));
        add(Ret(t()));

        add(Ld(r(E), c(5)));
        add(Ret(t()));
      }
    };

    stepUntilComplete();
    String resultingJava = generateAndDecompile();
    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.A = 1;
              this.$5();
              this.B = 2;
              this.E = 5;
           }

           public void $5() {
              this.D = 4;
           }
        }
        """, resultingJava);


    List<Routine> routines = getRoutineManager().getRoutines();


    Assert.assertEquals(2, routines.size());
    assertBlockAddresses(routines.get(0).getBlocks().get(0), 0, 3);
    assertBlockAddresses(routines.get(0).getBlocks().get(1), 7, 8);


    assertBlockAddresses(routines.get(1).getBlocks().get(0), 5, 6);
  }


  @Test
  public void recursiveInnerRoutineWithContinuation() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(1)));
        add(Call(t(), c(5)));
        add(Ld(r(B), c(2)));

        add(Ld(r(C), c(3)));
        add(Call(t(), c(5)));
        add(Ld(r(D), c(6))); // 5
        add(Ret(t()));
      }
    };

    stepUntilComplete();

    String resultingJava = generateAndDecompile();
    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.A = 1;
              this.$5();
              this.B = 2;
              this.C = 3;
              this.$5();
              this.$5();
           }

           public void $5() {
              this.D = 6;
           }
        }
        """, resultingJava);

    List<Routine> routines = getRoutineManager().getRoutinesInDepth();

    Assert.assertEquals(2, routines.size());
    Routine routine0 = routines.get(0);
    Routine routine1 = routines.get(1);
    assertBlockAddresses(routine0.getBlocks().get(0), 0, 4);

    Block subroutineBlock = routine1.getBlocks().get(0);
    assertBlockAddresses(subroutineBlock, 5, 6);

    Assert.assertEquals(subroutineBlock, routine1.getBlocks().get(0));
  }

  @Test
  public void simpleRoutineTest() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(10)));
        add(Ld(r(B), c(20)));
        add(Ret(t()));
      }
    };

    stepUntilComplete();
    String resultingJava = generateAndDecompile();
    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.A = 10;
              this.B = 20;
           }
        }
        """, resultingJava);


    List<Routine> routines = getRoutineManager().getRoutines();


    Assert.assertEquals(1, routines.size());
    assertBlockAddresses(routines.get(0).getBlocks().get(0), 0, 2);
  }

  @Test
  public void nonConsecutiveBlocksTest() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(1)));
        add(JP(c(10), t()));
        add(Ld(r(A), c(2)));
        add(Ld(r(A), c(3)));
        add(Call(t(), c(8)));
        add(Ld(r(B), c(2)));
        add(Ret(t()));
        add(Ld(r(C), c(3)));

        add(Ld(r(D), c(4)));
        add(Ret(t()));

        add(Ld(r(E), c(5)));
        add(JP(c(3), t()));
      }
    };

    stepUntilComplete();
    String resultingJava = generateAndDecompile();
    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.A = 1;
              this.E = 5;
              this.A = 3;
              this.$8();
              this.B = 2;
           }

           public void $8() {
              this.D = 4;
           }
        }
        """, resultingJava);


    List<Routine> routines = getRoutineManager().getRoutines();


    Assert.assertEquals(2, routines.size());
    assertBlockAddresses(routines.get(0).getBlocks().get(0), 0, 1);
    assertBlockAddresses(routines.get(0).getBlocks().get(1), 3, 6);
    assertBlockAddresses(routines.get(0).getBlocks().get(2), 10, 11);
    assertBlockAddresses(routines.get(1).getBlocks().get(0), 8, 9);
  }

  @Test
  public void recursiveRoutineTest() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(2)));
        add(Dec(r(A)));
        add(Call(nz(), c(1)));
        add(Ret(t()));
      }
    };

    stepUntilComplete();

    String resultingJava = generateAndDecompile();
    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.A = 2;
              this.$1();
           }

           public void $1() {
              this.A = this.alu("dec", this.A);
              if(this.flag(64, true)) {
                 this.$1();
              }

           }
        }
        """, resultingJava);


    List<Routine> routines = getRoutineManager().getRoutines();
    Assert.assertEquals(2, routines.size());

    assertBlockAddresses(routines.get(0).getBlocks().get(0), 0, 0);
    assertBlockAddresses(routines.get(1).getBlocks().get(0), 1, 3);

  }

  @Test
  public void multipleCallsAndRetsTest() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {

        add(Ld(r(A), c(50)));
        add(Call(t(), c(6)));
        add(Ld(r(B), c(60)));
        add(Call(t(), c(8)));
        add(Ld(r(C), c(70)));
        add(Ret(t()));


        add(Ld(r(D), c(80)));
        add(Ret(t()));


        add(Ld(r(E), c(90)));
        add(Ret(t()));
      }
    };


    stepUntilComplete();
    String resultingJava = generateAndDecompile();
    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.A = 50;
              this.$6();
              this.B = 60;
              this.$8();
              this.C = 70;
           }

           public void $6() {
              this.D = 80;
           }

           public void $8() {
              this.E = 90;
           }
        }
        """, resultingJava);


    List<Routine> routines = getRoutineManager().getRoutines();


    Assert.assertEquals(3, routines.size());
    Routine routine0 = routines.get(0);
    assertBlockAddresses(routine0.getBlocks().get(0), 0, 5);
    assertBlockAddresses(routines.get(1).getBlocks().get(0), 6, 7);
    assertBlockAddresses(routines.get(2).getBlocks().get(0), 8, 9);
  }

  @Test
  public void poppingReturnAddress() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(2)));
        add(Call(t(), c(6)));
        add(Ld(r(C), c(3)));
        add(Ld(r(C), c(4)));
        add(Ld(r(C), c(5))); // 4
        add(Ret(t()));

        add(Ld(r(D), c(4)));  // 6
        add(JP(c(10), t()));
        add(Ld(r(E), c(5)));
        add(Ret(t()));

        add(Pop(r(HL)));  // 10
        add(Ld(r(A), c(6)));
        add(JP(c(4), t()));
      }
    };


    stepUntilComplete();
    String resultingJava = generateAndDecompile();
    List<Routine> routines = getRoutineManager().getRoutines();
    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              int var1 = this.SP();
              this.A = 2;
              this.push(2);
              int var3 = this.SP();
              this.$6();
              if(this.unwinding()) {
                 int var2 = var3 + 2;
                 int[] var5 = new int[]{11};
                 if(this.ownAddress(var1, var2, var5) == 11) {
                    this.$11();
                 }

              } else {
                 int var4 = this.SP();
                 if((var3 - var4 & '\\uffff') >= '\\u8000') {
                    if(var4 == (var3 + 2 & '\\uffff')) {
                       return;
                    }
                 } else {
                    this.pop();
                 }

                 this.C = 3;
                 this.C = 4;
                 this.$4();
              }
           }

           public void $4() {
              this.C = 5;
           }

           public void $6() {
              this.D = 4;
              this.unwind(11, "HL");
           }

           public void $11() {
              this.A = 6;
              this.$4();
           }
        }
        """, resultingJava);


    Assert.assertEquals("0-3 4-5 6-7 11-12", layout(routines));
  }

  @Test
  public void aVirtualPopGoesWithTheRoutineThatKeepsItsAddressWhenTheRoutineIsSplit() {
    // Sir Fred A2F9 (1104-sf5, frame 3148): A298 pops the return of EA4D's CALL at A2F9 and goes on in the main loop, so that POP was virtual, keyed by the instruction before it, and $EA04 catches at A2FA popping into HL; the CALL A2B2 of 7E39 then split the routine at A2B2 through Routine.split, which moved the block but not the virtual pop: {A2B2:A2F8} popped for real, unwound to A2FA and the catch popped again
    setUpMemory();
    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Call(t(), c(3)));
        add(Ld(r(B), c(3)));
        add(Ret(t()));
        add(Ld(r(A), c(1))); // 3
        add(Inc(r(D)));
        add(Pop(r(HL))); // 5: takes the return of the call at 0, whose routine goes on at 6
        add(Inc(r(E)));
        add(Ret(t()));
      }
    };
    stepUntilComplete();
    Routine routine = getRoutineManager().findRoutineAt(3);
    Assert.assertEquals(Map.of(4, 5), routine.getVirtualPop());
    Routine tail = routine.split(4, -1);
    Assert.assertEquals(Map.of(4, 5), tail.getVirtualPop());
    Assert.assertEquals(Map.of(), routine.getVirtualPop());
  }

  @Test
  public void popping2ReturnAddresses() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(2)));
        add(Call(t(), c(6)));
        add(Ld(r(C), c(3)));
        add(Ld(r(C), c(4)));
        add(Ld(r(C), c(5))); // 4
        add(Ret(t()));

        add(Ld(r(D), c(4)));  // 6
        add(Call(t(), c(11)));
        add(Ret(t()));
        add(Ld(r(E), c(5)));
        add(Ret(t()));

        add(Dec(r(A))); // 11
        add(JP(c(15), nz()));
        add(Ld(r(E), c(8)));
        add(Ret(t()));

        add(Pop(r(HL))); // 15
        add(Pop(r(HL)));
        add(Ld(r(A), c(61)));
        add(Ld(r(B), c(62)));
        add(JP(c(4), t()));
      }
    };


    stepUntilComplete();
    String resultingJava = generateAndDecompile();

    List<Routine> routines = getRoutineManager().getRoutines();

    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              int var1 = this.SP();
              this.A = 2;
              this.push(2);
              int var3 = this.SP();
              this.$6();
              if(this.unwinding()) {
                 int var2 = var3 + 2;
                 int[] var5 = new int[]{17};
                 if(this.ownAddress(var1, var2, var5) == 17) {
                    this.$17();
                    return;
                 }

                 int[] var6 = new int[]{2};
                 if(this.ownAddress(var1, var2, var6) == -1) {
                    return;
                 }
              } else {
                 int var4 = this.SP();
                 if((var3 - var4 & '\\uffff') >= '\\u8000') {
                    if(var4 == (var3 + 2 & '\\uffff')) {
                       return;
                    }
                 } else {
                    this.pop();
                 }
              }

              this.$2();
           }

           public void $2() {
              this.C = 3;
              this.C = 4;
              this.$4();
           }

           public void $4() {
              this.C = 5;
           }

           public void $6() {
              int var1 = this.SP();
              this.D = 4;
              this.push(8);
              int var3 = this.SP();
              this.$11();
              if(!this.unwinding()) {
                 int var4 = this.SP();
                 if((var3 - var4 & '\\uffff') >= '\\u8000') {
                    if(var4 == (var3 + 2 & '\\uffff')) {
                       return;
                    }
                 } else {
                    this.pop();
                 }

                 this.unwind(this.pop());
              } else {
                 int var2 = var3 + 2;

                 while(true) {
                    int[] var5 = new int[]{16};
                    if(this.ownAddress(var1, var2, var5) != 16) {
                       return;
                    }

                    this.unwind(17, "HL");
                    var2 = var3 + 2;
                 }
              }
           }

           public void $11() {
              this.A = this.alu("dec", this.A);
              if(this.flag(64, true)) {
                 this.unwind(16, "HL");
              } else {
                 this.E = 8;
              }
           }

           public void $17() {
              this.A = 61;
              this.B = 62;
              this.$4();
           }
        }
        """, resultingJava);


    Assert.assertEquals("0-1 2-3 4-5 6-8 11-14 17-19", layout(routines));
  }

  @Test
  public void popping2ReturnAddressesB() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(2)));
        add(Call(t(), c(7)));
        add(Ld(r(C), c(2)));
        add(Call(t(), c(22)));
        add(Ld(r(C), c(3)));
        add(Ld(r(C), c(5))); // 5
        add(Ret(t()));

        add(Ld(r(D), c(4)));  // 7
        add(Cp(c(3)));
        add(Call(z(), c(13)));
        add(Ret(t()));
        add(Ld(r(E), c(5)));
        add(Ret(t()));

        add(Ld(r(C), c(40))); // 13
        add(JP(c(16), t()));
        add(Ret(t()));

        add(Pop(r(HL))); // 16
        add(Ld(r(E), c(71)));
        add(Pop(r(HL)));
        add(Ld(r(A), c(61)));
        add(Ld(r(B), c(62)));
        add(JP(c(4), t()));

        add(Ld(r(D), c(41)));  // 22
        add(Ld(r(E), c(51)));
        add(JP(c(18), t()));
      }
    };


    stepUntilComplete();
    String resultingJava = generateAndDecompile();

    List<Routine> routines = getRoutineManager().getRoutines();

    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              int var1 = this.SP();
              this.A = 2;
              this.push(2);
              int var3 = this.SP();
              this.$7();
              int var2;
              if(this.unwinding()) {
                 var2 = var3 + 2;
                 int[] var8 = new int[]{19};
                 if(this.ownAddress(var1, var2, var8) == 19) {
                    this.$19();
                    return;
                 }

                 int[] var9 = new int[]{2};
                 if(this.ownAddress(var1, var2, var9) == -1) {
                    return;
                 }
              } else {
                 int var4 = this.SP();
                 if((var3 - var4 & '\\uffff') >= '\\u8000') {
                    if(var4 == (var3 + 2 & '\\uffff')) {
                       return;
                    }
                 } else {
                    this.pop();
                 }
              }

              this.$2();
              if(this.unwinding()) {
                 var2 = var1;
                 int[] var5 = new int[]{19};
                 if(this.ownAddress(var1, var1, var5) == 19) {
                    this.$19();
                 } else {
                    while(true) {
                       int[] var6 = new int[]{2};
                       if(this.ownAddress(var1, var2, var6) != 2) {
                          break;
                       }

                       this.$2();
                       if(!this.unwinding()) {
                          break;
                       }

                       var2 = var1;
                       int[] var7 = new int[]{19};
                       if(this.ownAddress(var1, var1, var7) == 19) {
                          this.$19();
                          return;
                       }
                    }

                 }
              }
           }

           public void $2() {
              int var1 = this.SP();
              this.C = 2;
              this.push(4);
              int var3 = this.SP();
              this.$22();
              if(this.unwinding()) {
                 int var2 = var3 + 2;
                 int[] var5 = new int[]{19};
                 if(this.ownAddress(var1, var2, var5) == 19) {
                    this.$19();
                 }

              } else {
                 int var4 = this.SP();
                 if((var3 - var4 & '\\uffff') >= '\\u8000') {
                    if(var4 == (var3 + 2 & '\\uffff')) {
                       return;
                    }
                 } else {
                    this.pop();
                 }

                 this.$4();
              }
           }

           public void $4() {
              this.C = 3;
              this.C = 5;
           }

           public void $7() {
              int var1 = this.SP();
              this.D = 4;
              this.alu("cp", this.A, 3);
              if(this.flag(64, false)) {
                 this.push(10);
                 int var3 = this.SP();
                 this.$13();
                 if(this.unwinding()) {
                    int var2 = var3 + 2;

                    while(true) {
                       int[] var5 = new int[]{17};
                       if(this.ownAddress(var1, var2, var5) != 17) {
                          break;
                       }

                       this.$17();
                       if(!this.unwinding()) {
                          break;
                       }

                       var2 = var3 + 2;
                    }

                    return;
                 }

                 int var4 = this.SP();
                 if((var3 - var4 & '\\uffff') >= '\\u8000') {
                    if(var4 == (var3 + 2 & '\\uffff')) {
                       return;
                    }
                 } else {
                    this.pop();
                 }
              }

              this.unwind(this.pop());
           }

           public void $13() {
              this.C = 40;
              this.unwind(17, "HL");
           }

           public void $17() {
              this.E = 71;
              this.unwind(19, "HL");
           }

           public void $19() {
              this.A = 61;
              this.B = 62;
              this.$4();
           }

           public void $22() {
              this.D = 41;
              this.E = 51;
              this.unwind(19, "HL");
           }
        }
        """, resultingJava);


    Assert.assertEquals("0-1 2-3 4-6 7-10 13-14 17-17 19-21 22-24", layout(routines));
  }

  @Test
  public void poppingReturnAddressWithPendingBranches() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(H), c(1)));
        add(Ld(r(A), c(2)));
        add(Call(t(), c(7)));
        add(Ld(r(C), c(3)));
        add(Ld(r(C), c(4)));
        add(Ld(r(C), c(5))); // 5
        add(Ret(t()));

        add(Ld(r(D), c(4)));  // 7
        add(Cp(c(3)));
        add(JP(c(19), nz()));
        add(Ld(r(H), c(2)));
        add(Ld(r(D), r(H)));  // 11
        add(JP(c(16), t()));

        add(Ld(r(E), c(5)));
        add(Ret(t()));
        add(Ld(r(H), c(3)));

        add(Pop(r(HL)));  // 16
        add(Ld(r(A), c(6)));
        add(JP(c(5), t()));

        add(Ld(r(A), c(61))); // 19
        add(JP(c(11), t()));
      }
    };


    stepUntilComplete();
    String resultingJava = generateAndDecompile();
    List<Routine> routines = getRoutineManager().getRoutines();
    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              int var1 = this.SP();
              this.H = 1;
              this.A = 2;
              this.push(3);
              int var3 = this.SP();
              this.$7();
              if(this.unwinding()) {
                 int var2 = var3 + 2;
                 int[] var5 = new int[]{17};
                 if(this.ownAddress(var1, var2, var5) == 17) {
                    this.$17();
                 }

              } else {
                 int var4 = this.SP();
                 if((var3 - var4 & '\\uffff') >= '\\u8000') {
                    if(var4 == (var3 + 2 & '\\uffff')) {
                       return;
                    }
                 } else {
                    this.pop();
                 }

                 this.C = 3;
                 this.C = 4;
                 this.$5();
              }
           }

           public void $5() {
              this.C = 5;
           }

           public void $7() {
              this.D = 4;
              this.alu("cp", this.A, 3);
              if(!this.flag(64, true)) {
                 this.H = 2;
              } else {
                 this.A = 61;
              }

              this.D = this.H;
              this.unwind(17, "HL");
           }

           public void $17() {
              this.A = 6;
              this.$5();
           }
        }
        """, resultingJava);


    Assert.assertEquals("0-4 5-6 7-20 17-18", layout(routines));
  }

  @Test
  public void callingSimpleRoutineWithRetZ() {
    setUpMemory();
    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(2)));
        add(Call(t(), c(8)));
        add(Ld(r(B), c(3)));

        add(Ld(r(A), c(0)));
        add(Call(t(), c(8)));
        add(Ld(r(B), c(4)));
        add(Ret(t()));

        add(Ld(r(C), c(4)));

        add(Ld(r(D), c(5))); // 8
        add(Or(r(A)));
        add(Ret(z()));
        add(Ld(r(D), c(6)));
        add(Ret(t()));
      }
    };

    stepUntilComplete();

    String resultingJava = generateAndDecompile();

    List<Routine> routines = getRoutineManager().getRoutines();

    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.A = 2;
              this.$8();
              this.B = 3;
              this.A = 0;
              this.$8();
              this.B = 4;
           }

           public void $8() {
              this.D = 5;
              this.A = this.alu("or", this.A, this.A);
              if(!this.flag(64, false)) {
                 this.D = 6;
              }
           }
        }
        """, resultingJava);


    Assert.assertEquals(2, routines.size());

    assertBlockAddresses(routines.get(0).getBlocks().get(0), 0, 6);
    assertBlockAddresses(routines.get(1).getBlocks().get(0), 8, 12);
  }

  @Test
  public void callingSimpleRoutineWithRetZInLoop() {
    setUpMemory();
    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(2)));
        add(Call(t(), c(5)));
        add(Ld(r(B), c(3)));
        add(Ret(t()));

        add(Ld(r(C), c(4)));

        add(Ld(r(D), c(5)));
        add(Dec(r(A)));
        add(Ret(z()));
        add(Ld(r(D), c(6)));
        add(JP(c(5), t()));
      }
    };

    stepUntilComplete();

    String resultingJava = generateAndDecompile();

    List<Routine> routines = getRoutineManager().getRoutines();

    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.A = 2;
              this.$5();
              this.B = 3;
           }

           public void $5() {
              while(true) {
                 this.D = 5;
                 this.A = this.alu("dec", this.A);
                 if(this.flag(64, false)) {
                    return;
                 }

                 this.D = 6;
              }
           }
        }
        """, resultingJava);


    Assert.assertEquals(2, routines.size());

    assertBlockAddresses(routines.get(0).getBlocks().get(0), 0, 3);
    assertBlockAddresses(routines.get(1).getBlocks().get(0), 5, 9);
  }

  @Test
  public void callingSimpleRoutineInDjnz() {
    setUpMemory();
    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(10)));
        add(Ld(r(B), c(2)));
        add(Push(r(BC)));
        add(Call(t(), c(11)));
        add(Ld(r(B), c(3)));
        add(Inc(r(A)));
        add(DJNZ(bnz(), c(-2)));
        add(Pop(r(BC)));
        add(DJNZ(bnz(), c(-7)));
        add(Ret(t()));
        add(Ld(r(C), c(4)));

        add(Ld(r(D), r(A)));
        add(Ret(t()));
      }
    };

    stepUntilComplete();

    String resultingJava = generateAndDecompile();
    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.A = 10;
              this.B = 2;

              do {
                 this.push(this.BC());
                 this.$11();
                 this.B = 3;

                 do {
                    this.A = this.alu("inc", this.A);
                    this.B = this.B - 1 & 255;
                 } while(this.B != 0);

                 this.BC(this.pop());
                 this.B = this.B - 1 & 255;
              } while(this.B != 0);

           }

           public void $11() {
              this.D = this.A;
           }
        }
        """, resultingJava);


    List<Routine> routines = getRoutineManager().getRoutines();

    Assert.assertEquals(2, routines.size());

    assertBlockAddresses(routines.get(0).getBlocks().get(0), 0, 9);
    assertBlockAddresses(routines.get(1).getBlocks().get(0), 11, 12);
  }


  @Test
  public void callingSimpleRoutineWithRetZ2() {
    setUpMemory();
    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(2)));
        add(Call(t(), c(5)));
        add(Ld(r(B), c(3)));
        add(Ret(t()));

        add(Ld(r(C), c(4)));

        add(And(r(A)));
        add(Ret(z()));
        add(Ld(r(D), c(6)));
        add(Ret(t()));
      }
    };

    stepUntilComplete();

    String resultingJava = generateAndDecompile();

    List<Routine> routines = getRoutineManager().getRoutines();

    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.A = 2;
              this.$5();
              this.B = 3;
           }

           public void $5() {
              this.A = this.alu("and", this.A, this.A);
              if(!this.flag(64, false)) {
                 this.D = 6;
              }
           }
        }
        """, resultingJava);


    Assert.assertEquals(2, routines.size());

    assertBlockAddresses(routines.get(0).getBlocks().get(0), 0, 3);
    assertBlockAddresses(routines.get(1).getBlocks().get(0), 5, 8);
  }

  @Test
  public void simpleRoutineWithContinuation() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(B), c(2)));
        add(Call(t(), c(4)));
        add(Ld(r(B), c(3)));
        add(Ret(t()));

        add(Ld(r(D), r(B)));
        add(Ret(nz()));
        add(Ld(r(B), c(4)));
        add(Ret(t()));
      }
    };

    stepUntilComplete();

    String resultingJava = generateAndDecompile();
    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.B = 2;
              this.$4();
              this.B = 3;
           }

           public void $4() {
              this.D = this.B;
              if(!this.flag(64, true)) {
                 this.B = 4;
              }
           }
        }
        """, resultingJava);


    List<Routine> routines = getRoutineManager().getRoutines();


    Assert.assertEquals(2, routines.size());

    Routine routine0 = routines.get(0);
    Assert.assertEquals(1, routine0.getBlocks().size());

    assertBlockAddresses(routine0.getBlocks().get(0), 0, 3);
  }

  @Test
  public void callingInnerRoutineOfOther() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(B), c(2)));
        add(Call(t(), c(7)));
        add(Ld(r(B), c(3)));
        add(Call(t(), c(5)));
        add(Ret(t()));

        add(Ld(r(A), c(1)));
        add(JR(t(), c(1)));
        add(Ld(r(A), c(2)));
        add(Ld(r(A), c(3)));
        add(Ld(r(A), c(4)));
        add(Ret(t()));
      }
    };

    stepUntilComplete();

    List<Routine> routines = getRoutineManager().getRoutinesInDepth();

    String resultingJava = generateAndDecompile();
    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.B = 2;
              this.$7();
              this.B = 3;
              this.$5();
           }

           public void $5() {
              this.A = 1;
              this.$8();
           }

           public void $7() {
              this.A = 2;
              this.$8();
           }

           public void $8() {
              this.A = 3;
              this.A = 4;
           }
        }
        """, resultingJava);


    Assert.assertEquals(4, routines.size());

    Routine routine0 = routines.get(0);
    Assert.assertEquals(1, routine0.getBlocks().size());

    assertBlockAddresses(routine0.getBlocks().get(0), 0, 4);
    assertBlockAddresses(routines.get(3).getBlocks().get(0), 8, 10);
  }


  @Test
  public void callingSharedCodeFromDifferentRoutines() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(1)));
        add(Call(t(), c(6)));
        add(Ld(r(B), c(8)));
        add(Call(t(), c(10)));
        add(Ld(r(C), c(8)));
        add(Ret(t()));

        add(Ld(r(B), c(1)));
        add(JP(c(14), nz()));
        add(Ld(r(B), c(2)));
        add(Ret(t()));

        add(Ld(r(C), c(1)));
        add(JP(c(14), nz()));
        add(Ld(r(C), c(2)));
        add(Ret(t()));

        add(Ld(r(H), c(1)));
        add(Ret(t()));
      }
    };


    stepUntilComplete();
    String resultingJava = generateAndDecompile();

    List<Routine> routines = getRoutineManager().getRoutines();

    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.A = 1;
              this.$6();
              this.B = 8;
              this.$10();
              this.C = 8;
           }

           public void $6() {
              this.B = 1;
              if(this.flag(64, true)) {
                 this.$14();
              } else {
                 this.B = 2;
              }
           }

           public void $10() {
              this.C = 1;
              if(this.flag(64, true)) {
                 this.$14();
              } else {
                 this.C = 2;
              }
           }

           public void $14() {
              this.H = 1;
           }
        }
        """, resultingJava);

    Assert.assertEquals(4, routines.size());
    Routine routine0 = routines.get(0);
    assertBlockAddresses(routine0.getBlocks().get(0), 0, 5);
    assertBlockAddresses(routines.get(1).getBlocks().get(0), 6, 9);
    assertBlockAddresses(routines.get(2).getBlocks().get(0), 10, 13);
    assertBlockAddresses(routines.get(3).getBlocks().get(0), 14, 15);
  }

  @Test
  public void callingSharedCodeInTheMiddleOfExistingRoutine() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(1)));
        add(Call(t(), c(6)));
        add(Ld(r(B), c(8)));
        add(Call(t(), c(10)));
        add(Ld(r(C), c(8)));
        add(Ret(t()));

        add(Ld(r(B), c(1)));
        add(Ld(r(C), c(2)));
        add(Ld(r(D), c(3)));
        add(Ret(t()));

        add(Ld(r(C), c(1)));
        add(JP(c(7), nz()));
        add(Ld(r(C), c(2)));
        add(Ret(t()));
      }
    };


    stepUntilComplete();

    List<Routine> routines = getRoutineManager().getRoutines();

    String resultingJava = generateAndDecompile();
    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.A = 1;
              this.$6();
              this.B = 8;
              this.$10();
              this.C = 8;
           }

           public void $6() {
              this.B = 1;
              this.$7();
           }

           public void $7() {
              this.C = 2;
              this.D = 3;
           }

           public void $10() {
              this.C = 1;
              if(this.flag(64, true)) {
                 this.$7();
              } else {
                 this.C = 2;
              }
           }
        }
        """, resultingJava);

    Assert.assertEquals(4, routines.size());
    Routine routine0 = routines.get(0);
    assertBlockAddresses(routine0.getBlocks().get(0), 0, 5);
    assertBlockAddresses(routines.get(1).getBlocks().get(0), 6, 6);
    assertBlockAddresses(routines.get(2).getBlocks().get(0), 7, 9);
    assertBlockAddresses(routines.get(3).getBlocks().get(0), 10, 13);
  }


  @Test
  public void callingSharedCodeInTheMiddleOfExistingRoutine2() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        int rut1 = 10;
        int rut2 = 12;

        add(Cp(c(1)));
        add(JP(c(6), nz()));
        add(JP(c(8), nz()));
        add(Call(nz(), c(rut2)));
        add(Ld(r(B), c(3)));
        add(Ret(t()));

        add(Ld(r(B), c(1)));
        add(JP(c(rut1), t()));
        add(Ld(r(B), c(2)));
        add(JP(c(rut1), t()));

        add(Ld(r(C), c(1)));
        add(JP(c(3), t()));

        add(Ld(r(C), c(2)));
        add(JP(c(4), t()));
      }
    };


    stepUntilComplete();

    List<Routine> routines = getRoutineManager().getRoutines();

    String resultingJava = generateAndDecompile();
    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.alu("cp", this.A, 1);
              if(this.flag(64, true)) {
                 this.$6();
              } else if(this.flag(64, true)) {
                 this.$8();
              } else {
                 this.$3();
              }
           }

           public void $3() {
              if(this.flag(64, true)) {
                 this.$12();
              }

              this.$4();
           }

           public void $4() {
              this.B = 3;
           }

           public void $6() {
              this.B = 1;
              this.$10();
           }

           public void $8() {
              this.B = 2;
              this.$10();
           }

           public void $10() {
              this.C = 1;
              this.$3();
           }

           public void $12() {
              this.C = 2;
              this.$4();
           }
        }
        """, resultingJava);

    Assert.assertEquals(7, routines.size());
    Routine routine0 = routines.get(0);
    assertBlockAddresses(routine0.getBlocks().get(0), 0, 2);
//    assertBlockAddresses(routines.get(1).getBlocks().get(0), 6, 6);
//    assertBlockAddresses(routines.get(2).getBlocks().get(0), 7, 9);
//    assertBlockAddresses(routines.get(3).getBlocks().get(0), 10, 13);
  }

  @Test
  public void callingSimpleRoutineWithRetZ2WithAndHL() {
    setUpMemory();
    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(2)));
        add(Call(t(), c(5)));
        add(Ld(r(B), c(3)));
        add(Ret(t()));

        add(Ld(r(C), c(4)));

        add(Ld(r(HL), c(10)));
        add(And(iRR(r(HL))));
        add(Ret(z()));
        add(Ld(r(D), c(6)));
        add(Ret(t()));
      }
    };

    stepUntilComplete();

    String resultingJava = generateAndDecompile();

    List<Routine> routines = getRoutineManager().getRoutines();

    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.A = 2;
              this.$5();
              this.B = 3;
           }

           public void $5() {
              this.HL(10);
              int var1 = this.mem(this.HL(), 6);
              this.A = this.alu("and", this.A, var1);
              if(!this.flag(64, false)) {
                 this.D = 6;
              }
           }
        }
        """, resultingJava);


    Assert.assertEquals(2, routines.size());

    assertBlockAddresses(routines.get(0).getBlocks().get(0), 0, 3);
    assertBlockAddresses(routines.get(1).getBlocks().get(0), 5, 9);
  }

  @Test
  public void resetStackInSharedCodeFromDifferentRoutines() {
    setUpMemory();

    int delta = 2;
    int resetSPLabel = 14 + delta;
    int firstRoutine = 6 + delta;
    int secondRoutine = 10 + delta;
    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Call(t(), c(2)));
        add(Ret(t()));

        add(Ld(r(A), c(1)));  // 2
        add(Call(t(), c(firstRoutine)));
        add(Ld(r(B), c(8))); // 4
        add(Call(t(), c(secondRoutine)));
        add(Ld(r(C), c(8))); // 6
        add(JP(c(2), t()));

        add(Ld(r(B), c(1)));  // 8
        add(JP(c(resetSPLabel), nz()));
        add(Ld(r(B), c(2))); //10
        add(Ret(t()));

        add(Ld(r(C), c(1)));  // 12
        add(JP(c(resetSPLabel), nz()));
        add(Ld(r(C), c(2))); // 14
        add(Ret(t()));

        add(Ld(r(H), c(1))); // 16
        add(Ld(r(SP), c(0xFFFF)));
        add(Ld(r(C), c(20))); // 18
        add(Ld(r(D), c(30)));
        add(JP(c(5 + delta), t())); // 20
      }
    };


    stepUntilComplete();
    String resultingJava = generateAndDecompile();

    List<Routine> routines = getRoutineManager().getRoutines();

    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              int var1 = this.SP();
              this.push(1);
              int var3 = this.SP();
              this.$2();
              if(!this.unwinding()) {
                 int var4 = this.SP();
                 if((var3 - var4 & '\\uffff') >= '\\u8000') {
                    if(var4 == (var3 + 2 & '\\uffff')) {
                       return;
                    }
                 } else {
                    this.pop();
                 }

              } else {
                 int var2 = var3 + 2;

                 while(true) {
                    int[] var5 = new int[]{18};
                    if(this.ownAddress(var1, var2, var5) != 18) {
                       break;
                    }

                    this.$18();
                    if(!this.unwinding()) {
                       break;
                    }

                    var2 = var1;
                 }

              }
           }

           public void $2() {
              int var1 = this.SP();
              if(!this.isNextPC(7)) {
                 ;
              }

              int var2;
              int[] var7;
              do {
                 while(true) {
                    this.A = 1;
                    this.push(4);
                    int var3 = this.SP();
                    this.$8();
                    if(this.unwinding()) {
                       var2 = var3 + 2;
                       break;
                    }

                    int var4 = this.SP();
                    if((var3 - var4 & '\\uffff') >= '\\u8000') {
                       if(var4 == (var3 + 2 & '\\uffff')) {
                          return;
                       }
                    } else {
                       this.pop();
                    }

                    this.B = 8;
                    this.push(6);
                    int var5 = this.SP();
                    this.$12();
                    if(this.unwinding()) {
                       var2 = var5 + 2;
                       break;
                    }

                    int var6 = this.SP();
                    if((var5 - var6 & '\\uffff') >= '\\u8000') {
                       if(var6 == (var5 + 2 & '\\uffff')) {
                          return;
                       }
                    } else {
                       this.pop();
                    }

                    this.C = 8;
                 }

                 var7 = new int[]{7};
              } while(this.ownAddress(var1, var2, var7) == 7);

           }

           public void $8() {
              this.B = 1;
              if(this.flag(64, true)) {
                 this.$16();
                 if(!this.unwinding()) {
                    ;
                 }
              } else {
                 this.B = 2;
              }
           }

           public void $12() {
              this.C = 1;
              if(this.flag(64, true)) {
                 this.$16();
                 if(!this.unwinding()) {
                    ;
                 }
              } else {
                 this.C = 2;
              }
           }

           public void $16() {
              int var1 = this.SP();

              int[] var4;
              do {
                 this.H = 1;
                 this.SP('\\uffff');
                 Runnable var3 = this::$18;
                 this.unwind(18, var3);
                 var4 = new int[]{16};
              } while(this.ownAddress(var1, var1, var4) == 16);

           }

           public void $18() {
              this.C = 20;
              this.D = 30;
              this.setNextAddress(7);
              this.$2();
              if(!this.unwinding()) {
                 ;
              }
           }
        }
        """, resultingJava);

    Assert.assertEquals("0-1 %d-%d %d-%d %d-%d %d-%d %d-%d".formatted(delta, 5 + delta, firstRoutine, firstRoutine + 3, secondRoutine, secondRoutine + 3, resetSPLabel, resetSPLabel, resetSPLabel + 2, resetSPLabel + 4), layout(routines));
  }


  @Test
  public void droppingReturnAddresses() {
    setUpMemory();

    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(DI());
        add(Ld(r(SP), c(0xFC00)));
        add(Ld(r(B), c(5)));
        add(Call(t(), c(7)));
        add(Call(t(), c(9)));
        add(Ld(r(B), c(3)));
        add(Ret(t()));

        add(Ld(r(D), r(B)));
        add(JP(c(1), nz()));
        add(Ld(r(B), c(4)));
        add(Ret(t()));
      }
    };

    stepUntilComplete();

    String resultingJava = generateAndDecompile();
    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.di();
              this.$1();
              if(!this.unwinding()) {
                 ;
              }
           }

           public void $1() {
              int var1 = this.SP();
              int var2;
              int var3;
              int var4;
              Runnable var7;
              if(!this.isNextPC(2)) {
                 this.SP('\\ufc00');
                 var7 = this::$2;
                 this.unwind(2, var7);
                 var2 = var1;
              } else {
                 this.B = 5;
                 this.push(4);
                 var3 = this.SP();
                 this.$7();
                 if(!this.unwinding()) {
                    var4 = this.SP();
                    if((var3 - var4 & '\\uffff') >= '\\u8000') {
                       if(var4 == (var3 + 2 & '\\uffff')) {
                          return;
                       }
                    } else {
                       this.pop();
                    }

                    this.$9();
                    this.B = 3;
                    return;
                 }

                 var2 = var3 + 2;
              }

              while(true) {
                 while(true) {
                    int[] var5 = new int[]{1, 2};
                    int var6 = this.ownAddress(var1, var2, var5);
                    if(var6 != 1) {
                       if(var6 != 2) {
                          return;
                       }

                       this.B = 5;
                       this.push(4);
                       var3 = this.SP();
                       this.$7();
                       if(!this.unwinding()) {
                          var4 = this.SP();
                          if((var3 - var4 & '\\uffff') >= '\\u8000') {
                             if(var4 == (var3 + 2 & '\\uffff')) {
                                return;
                             }
                          } else {
                             this.pop();
                          }

                          this.$9();
                          this.B = 3;
                          return;
                       }

                       var2 = var3 + 2;
                    } else {
                       this.SP('\\ufc00');
                       var7 = this::$2;
                       this.unwind(2, var7);
                       var2 = var1;
                    }
                 }
              }
           }

           public void $7() {
              this.D = this.B;
              if(this.flag(64, true)) {
                 this.SP('\\ufc00');
                 Runnable var1 = this::$2;
                 this.unwind(2, var1);
              } else {
                 this.$9();
              }
           }

           public void $9() {
              this.B = 4;
           }

           public void $2() {
              this.setNextAddress(2);
              this.$1();
           }
        }
        """, resultingJava);

    List<Routine> routines = getRoutineManager().getRoutines();
    Assert.assertEquals(4, routines.size());
  }


  @Test
  public void splittingARoutineMovesTheDroppedReturnPointsLandingInTheNewPart() {
    // Renegade: the RET after a stack reset got its own routine, taking the longjmp's landing with it
    setUpMemory();
    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(2)));
        add(Inc(r(E)));
        add(Ret(t()));
      }
    };
    stepUntilComplete();
    Routine routine = getRoutineManager().findRoutineAt(0);
    routine.addReturnPointDropped(0x1234, 2);
    routine.splitAt(2);
    Assert.assertEquals(Set.of(2), Set.copyOf(getRoutineManager().findRoutineAt(2).getReturnPointsDropped().get(0x1234)));
    Assert.assertTrue(routine.getReturnPointsDropped().isEmpty());
  }

  @Test
  public void splittingAtTheStartOfTheBlockThatHoldsTheEntryLeavesTheEntryInTheRoutine() {
    // Renegade 128K 8313: the code below the entry joined its block, and splitting at 8309 took 8313 from its CALL
    setUpMemory();
    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(2)));
        add(Inc(r(E)));
        add(JP(c(4), t()));
        add(Nop());
        add(Ret(t()));
      }
    };
    stepUntilComplete();
    Routine routine = getRoutineManager().findRoutineAt(0);
    routine.setEntryPoint(1);
    routine.splitAt(0);
    Assert.assertEquals(1, getRoutineManager().findRoutineAt(1).getEntryPoint());
    Assert.assertEquals(0, getRoutineManager().findRoutineAt(0).getEntryPoint());
  }

  @Test
  public void aSiteWithRecordedVersionsSwitchesOverThem() {
    setUpMemory();
    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(2)));
        add(Inc(r(E)));
        add(Ret(t()));
      }
    };
    CodeVersions versions = getSymbolicExecutionAdapter().getStackAnalyzer().codeVersions;
    versions.record(1, new int[]{0x1C}, new int[]{0x14});
    versions.decodeWith(RemoteZ80Translator.decoder());

    stepUntilComplete();

    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.A = 2;
              int var1 = this.codeHash(1, 1);
              if(var1 == 59) {
                 this.fetched(1);
                 this.E = this.alu("inc", this.E);
              } else if(var1 == 51) {
                 this.fetched(1);
                 this.D = this.alu("inc", this.D);
              } else {
                 int var2 = this.executeMutantCode(1);
                 if(this.unwinding()) {
                    return;
                 }

                 if(var2 != 2) {
                    if(var2 != -1) {
                       this.goOnFrom(var2);
                       if(this.unwinding()) {
                          return;
                       }
                    }

                    return;
                 }
              }

           }
        }
        """, generateAndDecompile());
  }

  @Test
  public void aMutantOpcodeWithoutVersionsRunsInTheEmulator() {
    setUpMemory();
    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Ld(r(A), c(2)));
        add(Inc(r(E)));
        add(Ret(t()));
      }
    };
    getSymbolicExecutionAdapter().getStackAnalyzer().codeVersions.mutant().add(1);

    stepUntilComplete();

    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.A = 2;
              int var1 = this.executeMutantCode(1);
              if(!this.unwinding()) {
                 if(var1 != 2) {
                    if(var1 != -1) {
                       this.goOnFrom(var1);
                       if(this.unwinding()) {
                          return;
                       }
                    }

                 }
              }
           }
        }
        """, generateAndDecompile());
  }

  @Test
  public void aPushedCodeAddressIsAPlantedContinuation() {
    setUpMemory();
    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Call(t(), c(2)));
        add(Ret(t()));
        add(Ld(r(HL), c(6)));  // 2
        add(Push(r(HL)));
        add(JP(c(8), t()));
        add(Nop());
        add(Ld(r(B), c(1)));  // 6
        add(Ret(t()));
        add(Ld(r(C), c(2)));  // 8
        add(Ret(t()));
      }
    };

    stepUntilComplete();

    Assert.assertEquals("""
        import com.fpetrola.z80.minizx.SpectrumApplication;

        public class JSW extends SpectrumApplication {
           public void $0() {
              this.push(1);
              int var1 = this.SP();
              this.$2();
              if(!this.unwinding()) {
                 int var2 = this.SP();
                 if((var1 - var2 & '\\uffff') >= '\\u8000') {
                    if(var2 == (var1 + 2 & '\\uffff')) {
                       return;
                    }
                 } else {
                    this.pop();
                 }

              }
           }

           public void $2() {
              this.HL(6);
              this.push(this.HL());
              this.C = 2;
              this.jump(this.pop());
              if(this.unwinding()) {
                 ;
              }

           }

           public void $6() {
              this.B = 1;
           }
        }
        """, generateAndDecompile());
  }


  @Test
  public void findRoutineAtFollowsSplitsMergesAndRemovals() {
    setUpMemory();
    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Call(t(), c(4)));
        add(Call(t(), c(7)));
        add(Ret(t()));
        add(Nop());
        add(Ld(r(B), c(1)));  // 4
        add(Inc(r(E)));
        add(Ret(t()));
        add(Ld(r(C), c(2)));  // 7
        add(Inc(r(D)));
        add(Ret(t()));
      }
    };
    stepUntilComplete();
    RoutineManager manager = getRoutineManager();
    assertFindsAsTheScan(manager);
    Routine second = manager.findRoutineAt(4), part = second.split(5, -1);
    assertFindsAsTheScan(manager);
    manager.merge(part, second);
    assertFindsAsTheScan(manager);
    manager.findRoutineAt(7).splitAt(8);
    assertFindsAsTheScan(manager);
    manager.removeRoutine(manager.findRoutineAt(0));
    assertFindsAsTheScan(manager);
  }

  private static void assertFindsAsTheScan(RoutineManager manager) {
    for (int address = 0; address < 12; address++) {
      int at = address;
      Assert.assertSame("at " + address, manager.getRoutines().stream().filter(routine -> routine.contains(at)).findFirst().orElse(null), manager.findRoutineAt(address));
    }
  }

  @Test
  public void inverseIndexesAnswerAsTheScansDidAlsoWhenATargetIsRecomputed() {
    setUpMemory();
    getSymbolicExecutionAdapter().new SymbolicInstructionFactoryDelegator() {
      {
        add(Call(t(), c(6)));
        add(JP(c(4), t()));
        add(Nop());
        add(Nop());
        add(Inc(r(E)));  // 4
        add(Ret(t()));
        add(Ld(r(B), c(1)));  // 6
        add(Nop());
        add(JP(c(4), nz()));
        add(Ret(t()));
      }
    };
    stepUntilComplete();
    RoutineManager manager = getRoutineManager();
    CodeVersions versions = new CodeVersions();
    versions.record(7, new int[]{0x00}, new int[]{0xFF});
    versions.record(7, new int[]{0x00}, new int[]{0xC7});
    versions.decodeWith(RemoteZ80Translator.decoder());
    manager.addReturnPoint(0, 5);
    Map<Integer, Integer> siteReturnPoints = Map.of(0, 5);
    assertIndexesAnswerAsTheScans(manager, versions, siteReturnPoints);
    manager.forgetCode(1, 2);
    manager.recordInstruction(7, manager.getInstructionAt(0));
    assertIndexesAnswerAsTheScans(manager, versions, siteReturnPoints);
    ((com.fpetrola.z80.instructions.types.ConditionalInstruction<?>) manager.getInstructionAt(8)).setJumpAddress(5);
    assertIndexesAnswerAsTheScans(manager, versions, siteReturnPoints);
  }

  private static void assertIndexesAnswerAsTheScans(RoutineManager manager, CodeVersions versions, Map<Integer, Integer> siteReturnPoints) {
    List<Integer> recorded = java.util.stream.IntStream.range(0, 0x40).filter(address -> manager.getInstructionAt(address) != null).boxed().toList();
    org.apache.commons.collections4.MultiValuedMap<Integer, Integer> sites = new org.apache.commons.collections4.multimap.HashSetValuedHashMap<>();
    recorded.forEach(address -> java.util.stream.Stream.concat(java.util.stream.Stream.of(manager.getInstructionAt(address)), versions.instructionVersions(address).stream().map(bytes -> versions.decode(address, bytes))).forEach(instruction -> {
      if (instruction instanceof com.fpetrola.z80.instructions.impl.Call call)
        sites.put(call.getJumpAddress(), address);
      if (instruction instanceof com.fpetrola.z80.instructions.impl.RST rst)
        sites.put(rst.getP(), address);
    }));
    Assert.assertEquals(sites, manager.callSitesByTarget(versions));
    java.util.function.BiPredicate<Routine, Integer> jumpedInto = (routine, entry) -> java.util.stream.Stream.concat(recorded.stream().filter(address -> !(manager.getInstructionAt(address) instanceof com.fpetrola.z80.instructions.impl.Call) && RoutineManager.fixedJumpTarget(manager.getInstructionAt(address)) == entry), manager.callers.get(entry).stream())
        .anyMatch(pc -> !manager.owns(routine, pc) && manager.findRoutineAt(pc) != null);
    java.util.function.BiPredicate<Routine, Integer> enteredFromOutside = (owner, address) -> owner.getEntryPoint() != address && (manager.jumpsOutsideTheFlow.get(address).stream().anyMatch(caller -> !manager.owns(owner, caller))
        || recorded.stream().anyMatch(from -> RoutineManager.fallsThrough(manager.getInstructionAt(from)) && manager.addressAfter(from) == address && !manager.owns(owner, from) && manager.findRoutineAt(from) != null)
        || manager.externalEntries.contains(address) || jumpedInto.test(owner, address)
        || manager.returnPoints.entries().stream().anyMatch(point -> point.getValue() == address && recorded.stream().anyMatch(site -> manager.getInstructionAt(site) instanceof com.fpetrola.z80.instructions.impl.Call call && call.getJumpAddress() == point.getKey() && !manager.owns(owner, site)))
        || siteReturnPoints.entrySet().stream().anyMatch(point -> point.getValue() == address && !manager.owns(owner, point.getKey())));
    for (Routine routine : manager.getRoutines()) {
      Set<Integer> landings = Set.of(5), candidates = new java.util.TreeSet<>(manager.externalEntries);
      candidates.addAll(manager.callers.keySet());
      candidates.addAll(sites.keySet());
      candidates.addAll(landings);
      candidates.addAll(manager.jumpsOutsideTheFlow.keySet());
      candidates.addAll(manager.returnPoints.values());
      candidates.addAll(siteReturnPoints.values());
      recorded.forEach(address -> {
        if (RoutineManager.fallsThrough(manager.getInstructionAt(address)) && !routine.contains(address))
          candidates.add(manager.addressAfter(address));
        if (RoutineManager.fixedJumpTarget(manager.getInstructionAt(address)) != -1)
          candidates.add(RoutineManager.fixedJumpTarget(manager.getInstructionAt(address)));
      });
      candidates.removeIf(address -> !routine.contains(address) || address == routine.getEntryPoint() || manager.getInstructionAt(address) == null || !(enteredFromOutside.test(routine, address) || landings.contains(address) || !sites.get(address).isEmpty()) && manager.callers.get(address).stream().allMatch(caller -> manager.owns(routine, caller)));
      Assert.assertEquals(routine.toString(), candidates, manager.entriesFromOutside(routine, landings, versions));
      for (int address = 0; address < 12; address++) {
        Assert.assertEquals(routine + " entered at " + address, enteredFromOutside.test(routine, address), manager.isEnteredFromOutside(routine, address));
        Assert.assertEquals(routine + " jumped into at " + address, jumpedInto.test(routine, address), manager.isJumpedIntoFromOtherRoutine(routine, address));
      }
    }
  }
}
