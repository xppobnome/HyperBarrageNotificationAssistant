package com.xppobnome.hybna.hook

import java.lang.reflect.Field
import java.lang.reflect.Method

/**
 * 反射工具类。
 *
 * libxposed API 102 不再提供旧版 XposedHelpers（findClass/findMethod/getObjectField/
 * callMethod 等），这些能力必须模块自带。这里提供模块 Hook 所需的完整反射封装：
 * 类/方法/字段定位、实例字段读写、静态字段读写、方法调用（含静态与私有）。
 */
object ReflectUtil {

    // ------------------------------------------------------------------ 类与方法

    /** 在给定 ClassLoader 中查找类，找不到返回 null（不抛异常）。 */
    fun findClass(name: String, classLoader: ClassLoader?): Class<*>? = try {
        Class.forName(name, false, classLoader)
    } catch (_: Throwable) {
        null
    }

    /** 在给定类中按名称和参数类型精确查找方法，找不到返回 null。 */
    fun findMethod(clazz: Class<*>, name: String, vararg parameterTypes: Class<*>): Method? = try {
        clazz.getDeclaredMethod(name, *parameterTypes)
    } catch (_: Throwable) {
        null
    }

    /**
     * 在类及其父类链中查找字段，找不到返回 null。
     * （很多字段声明在父类，getDeclaredField 只能命中当前类。）
     */
    fun findField(clazz: Class<*>, name: String): Field? {
        var c: Class<*>? = clazz
        while (c != null) {
            try {
                return c.getDeclaredField(name)
            } catch (_: Throwable) {
                c = c.superclass
            }
        }
        return null
    }

    // ------------------------------------------------------------------ 字段读写

    /** 读取实例字段（含父类、含私有），失败返回 null。 */
    fun getField(obj: Any?, fieldName: String): Any? {
        if (obj == null) return null
        return try {
            val f = findField(obj.javaClass, fieldName) ?: return null
            f.isAccessible = true
            f.get(obj)
        } catch (_: Throwable) {
            null
        }
    }

    /** 写入实例字段（含父类、含私有），返回是否成功。 */
    fun setField(obj: Any?, fieldName: String, value: Any?): Boolean {
        if (obj == null) return false
        return try {
            val f = findField(obj.javaClass, fieldName) ?: return false
            f.isAccessible = true
            f.set(obj, value)
            true
        } catch (_: Throwable) {
            false
        }
    }

    /** 读取静态字段（含父类、含私有），失败返回 null。 */
    fun getStaticField(clazz: Class<*>?, fieldName: String): Any? {
        if (clazz == null) return null
        return try {
            val f = findField(clazz, fieldName) ?: return null
            f.isAccessible = true
            f.get(null)
        } catch (_: Throwable) {
            null
        }
    }

    // ------------------------------------------------------------------ 方法调用

    /**
     * 在对象上调用方法（按方法名 + 实参运行时类型匹配），支持私有方法。
     * 返回结果，失败返回 null。
     */
    fun invoke(obj: Any?, methodName: String, vararg args: Any?): Any? {
        if (obj == null) return null
        return try {
            val method = findMethodByArgs(obj.javaClass, methodName, args) ?: return null
            method.isAccessible = true
            method.invoke(obj, *args)
        } catch (_: Throwable) {
            null
        }
    }

    /** 调用静态方法，失败返回 null。 */
    fun invokeStatic(clazz: Class<*>?, methodName: String, vararg args: Any?): Any? {
        if (clazz == null) return null
        return try {
            val method = findMethodByArgs(clazz, methodName, args) ?: return null
            method.isAccessible = true
            method.invoke(null, *args)
        } catch (_: Throwable) {
            null
        }
    }

    /** 按实参运行时类型查找最匹配的方法（含父类）。 */
    private fun findMethodByArgs(clazz: Class<*>, name: String, args: Array<out Any?>): Method? {
        var c: Class<*>? = clazz
        while (c != null) {
            val candidates = c.declaredMethods.filter { it.name == name && it.parameterTypes.size == args.size }
            // 优先精确匹配
            candidates.firstOrNull { m -> matchesExact(m.parameterTypes, args) }?.let { return it }
            // 再尝试可赋值匹配
            candidates.firstOrNull { m -> matchesAssignable(m.parameterTypes, args) }?.let { return it }
            c = c.superclass
        }
        return null
    }

    private fun matchesExact(paramTypes: Array<Class<*>>, args: Array<out Any?>): Boolean {
        for (i in paramTypes.indices) {
            val arg = args[i]
            if (arg == null) {
                if (paramTypes[i].isPrimitive) return false
            } else if (paramTypes[i] != box(arg.javaClass)) {
                return false
            }
        }
        return true
    }

    private fun matchesAssignable(paramTypes: Array<Class<*>>, args: Array<out Any?>): Boolean {
        for (i in paramTypes.indices) {
            val arg = args[i]
            val p = paramTypes[i]
            if (arg == null) {
                if (p.isPrimitive) return false
            } else {
                val boxed = box(p)
                if (!boxed.isAssignableFrom(box(arg.javaClass))) return false
            }
        }
        return true
    }

    private fun box(c: Class<*>): Class<*> = when {
        c == java.lang.Integer.TYPE -> java.lang.Integer::class.java
        c == java.lang.Long.TYPE -> java.lang.Long::class.java
        c == java.lang.Boolean.TYPE -> java.lang.Boolean::class.java
        c == java.lang.Float.TYPE -> java.lang.Float::class.java
        c == java.lang.Double.TYPE -> java.lang.Double::class.java
        c == java.lang.Byte.TYPE -> java.lang.Byte::class.java
        c == java.lang.Short.TYPE -> java.lang.Short::class.java
        c == java.lang.Character.TYPE -> java.lang.Character::class.java
        else -> c
    }
}
