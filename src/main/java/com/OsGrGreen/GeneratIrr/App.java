package com.OsGrGreen.GeneratIrr;


import org.objectweb.asm.*;
import java.io.FileOutputStream;
import static org.objectweb.asm.Opcodes.*;
import java.util.List;
import java.util.ArrayList;
import java.util.LinkedList;

public class App {


  static private class Node {
    public Label label;
    public List<Node> successors;

    public Node(Label l){
      this.label = l;
      this.successors = new ArrayList<>();
    }
    @Override
    public String toString() {
      String l = label == null ? "start" : label.toString();
      String s = "[";
      for (Node n : successors) {
        s += n.label + ";";
      }
      s += "]";
      return l + ":" + s;
    }
  }

  public static void main(String[] args) throws Exception {

    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);

    if (args.length > 0 && args[0].toLowerCase().equals("--help")) {
      System.out.println("Run with: java -jar this.jar <size of connected loops> <num entries into main> <pre nodes> <additional irreducibility> <size of main loop> <number of exits>");
      return;
    }
    cw.visit(V1_8, ACC_PUBLIC, "GeneratedCFG", null, "java/lang/Object", null);

    int connectedSize = args.length > 0 ? Integer.parseInt(args[0]) : 2;

    int entries = args.length > 1 ? Integer.parseInt(args[1]) : 0;

    int succNodes = args.length > 2 ? Integer.parseInt(args[2]) : 1;

    int additionalIrr = args.length > 3 ? Integer.parseInt(args[3]) : 0;

    int mainSize = args.length > 4 ? Integer.parseInt(args[4]) : 1;

    int exitsMain = args.length > 5 ? Integer.parseInt(args[5]) : 1;

    generateConstructor(cw);

    //generateCannonical(cw, connectedSize, entries, succNodes, 2);

    Node start = generateCannonicalStructure(connectedSize, entries, succNodes, 1, additionalIrr, mainSize, exitsMain);

    createGraph(start, cw);

    generateMain(cw);

    cw.visitEnd();

    // Write class file
    try (FileOutputStream fos = new FileOutputStream("GeneratedCFG.class")) {
      fos.write(cw.toByteArray());
    }
  }

  public static void generateConstructor(ClassVisitor cw) {
    // Constructor
    MethodVisitor ctor = cw.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
    ctor.visitCode();
    ctor.visitVarInsn(ALOAD, 0);
    ctor.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
    ctor.visitInsn(RETURN);
    ctor.visitMaxs(0, 0);
    ctor.visitEnd(); 
  }

  public static Node generateCannonicalStructure(int connectedSize, int entries, int succNodes, int preNodes, int additionalIrr, int mainSize, int exitsMain) {

    Node start = new Node(null);
    Node current = addSeqNodes(start, preNodes);

    // Create irreducible entries

    List<Node> main_irr = new ArrayList<Node>();
    for (int i = 0; i < 2; i++) {
      Label l = new Label();
      Node n = new Node(l);
      current.successors.add(n);
      main_irr.add(n);
    }
    // Create additional paths to first and second entry
    for (int i = 0; i < entries; i++) {
      Node target = main_irr.get(i % main_irr.size());
      current.successors.add(target);
    }

    // Create loop between entries
    addMainLoop(main_irr, mainSize);

    // Create merge_point 
    Node merge = new Node(new Label());
    if (mainSize > 0) {
      List<Node> work = main_irr;
      for (int i = 0; i < exitsMain; i++) {
        List<Node> next = new ArrayList<>();
        for (int j = 0; j < work.size(); j++) {
            Node n = work.get(j).successors.get(0); 
            next.add(n);
            Node before_merge = addSeqNodes(n, 1);
            before_merge.successors.add(merge);
        }
        work = next;
      }
    } else {
      for (Node n : main_irr) {
        Node before_merge = addSeqNodes(n, 1);
        before_merge.successors.add(merge);
      }
    }

    for (Node n : main_irr) addLoopNodes(n, connectedSize, true);

    if (additionalIrr > 0) {
      List<Node> work = main_irr;
      for (int i = 0; i < additionalIrr; i++) {
        List<Node> next = new ArrayList<>();
        for (int j = 0; j < work.size(); j++) {
            Node n = work.get(j).successors.get(0); 
            next.add(n);
            current.successors.add(n);
        }
        work = next;
      }
    } 

    return start;
  }

  public static void createGraph(Node start, ClassVisitor cw) {
    MethodVisitor mv = cw.visitMethod(ACC_PUBLIC + ACC_STATIC, "test", "()V", null, null);
    mv.visitCode();

    List<Node> visited = new ArrayList<>();
    LinkedList<Node> workList = new LinkedList<>();
    workList.push(start);
    while (workList.size() > 0) {
      Node n = workList.pop();
      if (n.label != null) {
       mv.visitLabel(n.label);
      }
      if (n.successors.size() <= 1) {
        mv.visitInsn(NOP);
      }
      if (n.successors.size() > 0) {
        for (int i = 0; i < n.successors.size() - 1; i++) {
          Node target = n.successors.get(i);
          if (!visited.contains(target)) workList.push(target);
          mv.visitInsn(ICONST_1);
          mv.visitJumpInsn(IFEQ, target.label);
          visited.add(target);
        }
        Node gotoTarget = n.successors.get(n.successors.size() - 1);
        if (!visited.contains(gotoTarget)) workList.push(gotoTarget);
        visited.add(gotoTarget);
        mv.visitJumpInsn(GOTO, gotoTarget.label);
      } else {
        mv.visitInsn(RETURN);
      }
    }

    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  public static void generateCannonical(ClassVisitor cw, int connectedSize, int entries, int succNodes, int additionalIrr) {

    // Method with irreducible CFG
    MethodVisitor mv = cw.visitMethod(ACC_PUBLIC + ACC_STATIC, "test", "()V", null, null);
    mv.visitCode();

    Label A = new Label();
    Label B = new Label();
    Label C = new Label();
    Label D = new Label();

    mv.visitLabel(A);
    if (entries > 1) {
      List<Label> mult_entries = generateNodes(entries);
      for (int i = 0; i < entries; i++) {
        mv.visitInsn(ICONST_1);
        Label target = i % 2 == 0 ? B : C;
        mv.visitJumpInsn(IFEQ, target);
      }
    }
    mv.visitInsn(ICONST_0);
    mv.visitJumpInsn(IFEQ, C); // branch 2
    // Fallthrough B

    // B
    mv.visitLabel(B);
    List<Label> BLoop = generateNodes(connectedSize);
    if (connectedSize > 0) {
      mv.visitInsn(ICONST_1);
      mv.visitJumpInsn(IFEQ, BLoop.get(0));
    } 
    mv.visitInsn(ICONST_0);
    mv.visitJumpInsn(IFEQ, D);

    // C
    mv.visitLabel(C); 
    List<Label> CLoop = generateNodes(connectedSize);
    if (connectedSize > 0) {
      mv.visitInsn(ICONST_1);
      mv.visitJumpInsn(IFEQ, CLoop.get(0));
    }

    mv.visitInsn(ICONST_1);
    mv.visitJumpInsn(IFEQ, B);

    // D (Return)
    Label end = new Label();
    mv.visitLabel(D);
    List<Label> afterIrr = generateNodes(succNodes);
    if (succNodes > 0) {
      mv.visitJumpInsn(GOTO, afterIrr.get(0));
    } else {
      mv.visitInsn(RETURN);
    }



    visitNodes(mv, BLoop, B);
    visitNodes(mv, CLoop, C);

    if (additionalIrr > 0) {
      addAdditionalIrr(mv, additionalIrr, afterIrr, BLoop, end);
    } else { 
      visitNodes(mv, afterIrr, end);
    }

    if (afterIrr.size() > 0) {
      mv.visitLabel(end);
      mv.visitInsn(RETURN);
    }

    mv.visitMaxs(2, 2);
    mv.visitEnd();

  }

  public static void addAdditionalIrr(MethodVisitor mv, int number, List<Label> source, List<Label> potentialTargets, Label trueTarget) {
    int added = 0;
    for (int i = 0; i < source.size(); i++) {
      Label src = source.get(i);
      mv.visitLabel(src);
      if (added < number) {
        Label l = potentialTargets.get(added);
        mv.visitInsn(ICONST_1);
        mv.visitJumpInsn(IFEQ, l);
      }
      Label target = i + 1 < source.size() ? source.get(i+1) : trueTarget;
      mv.visitJumpInsn(GOTO, target);
    }
  }

  public static void addMainLoop(List<Node> entries, int number) {
    List<Node> prev = entries;
    boolean changed = false;
    for(int i = 0; i < number; i++) {
      changed = true;
      List<Node> next = new ArrayList<>();
      for( int j = 0; j < prev.size(); j++) {
        Label l = new Label();
        Node n = new Node(l);
        prev.get(j).successors.add(n);
        next.add(n);
      }
      prev = next;
    }
    if (changed) {
      for (int i = 0; i < prev.size(); i++) {
        prev.get(i).successors.add(entries.get((i + 1) % entries.size()));
      }
    } else { 
      for (int i = 0; i < prev.size(); i++) {
        for (int j = 0; j < prev.size(); j++) {
          if (i == j) continue;
          prev.get(i).successors.add(entries.get(j));
        }
      }
    }
  }

  public static Node addLoopNodes(Node pred, int number, boolean addStart){
    Node prev = pred;
    for (int i = 0; i < number; i++) {
      Label tmp = new Label();
      Node n = new Node(tmp);
      if (addStart) {
        prev.successors.add(0, n);
      } else { 
        prev.successors.add(n);
      }
      prev = n;
    }
    if (pred != prev) prev.successors.add(pred);
    return pred;
  }

  public static Node addSeqNodes(Node pred, int number){
    Node prev = pred;
    for (int i = 0; i < number; i++) {
      Label tmp = new Label();
      Node n = new Node(tmp);
      prev.successors.add(n);
      prev = n;
    }
    return prev;
  }

  public static List<Label> generateNodes(int number){
    List<Label> target = new ArrayList<Label>();
    for (int i = 0; i < number; i++) {
      Label tmp = new Label();
      target.add(tmp);
    }
    return target;
  }

  public static void visitNodes(MethodVisitor mv, List<Label> labels, Label end) { 
    for (int i = 0; i < labels.size(); i++) {
      Label tmp = labels.get(i);
      mv.visitLabel(tmp); 
      mv.visitInsn(NOP);
      Label target = i + 1 < labels.size() ? labels.get(i+1) : end;
      mv.visitJumpInsn(GOTO, target);
    }
  }

  public static void generateMain(ClassVisitor cw){
    MethodVisitor main = cw.visitMethod(
        ACC_PUBLIC + ACC_STATIC,
        "main",
        "([Ljava/lang/String;)V",
        null,
        null
        );

    main.visitCode();

    // call test()
    main.visitMethodInsn(
        INVOKESTATIC,
        "GeneratedCFG",
        "test",
        "()V",
        false
        );

    main.visitInsn(RETURN);
    main.visitMaxs(0, 0);
    main.visitEnd();

  }

}
